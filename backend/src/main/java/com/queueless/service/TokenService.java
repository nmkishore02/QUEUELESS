package com.queueless.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.dto.TokenResponse;
import com.queueless.entity.ServiceEntity;
import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;
import com.queueless.entity.TokenStatusHistory;
import com.queueless.entity.User;
import com.queueless.exception.ConflictException;
import com.queueless.exception.ResourceNotFoundException;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;
import com.queueless.repository.TokenSequenceRepository;
import com.queueless.repository.TokenStatusHistoryRepository;
import com.queueless.repository.UserRepository;

/**
 * Customer-side queue rules: generate a token, see position, cancel.
 */
@Service
public class TokenService {

    private static final List<TokenStatus> ACTIVE_STATUSES = List.of(TokenStatus.WAITING, TokenStatus.CALLED);
    private static final String DUPLICATE_MESSAGE = "You already have an active token for this service";

    private final TokenRepository tokenRepository;
    private final TokenSequenceRepository sequenceRepository;
    private final TokenStatusHistoryRepository historyRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public TokenService(TokenRepository tokenRepository, TokenSequenceRepository sequenceRepository,
            TokenStatusHistoryRepository historyRepository, ServiceRepository serviceRepository,
            UserRepository userRepository, Clock clock) {
        this.tokenRepository = tokenRepository;
        this.sequenceRepository = sequenceRepository;
        this.historyRepository = historyRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Issues the next token of today's queue for a service.
     *
     * @Transactional makes every step below one unit of work: either the
     * counter moves AND the token AND its history row are saved, or (on any
     * exception) none of it is.
     */
    @Transactional
    public TokenResponse generateToken(Long userId, Long serviceId) {
        ServiceEntity service = serviceRepository.findById(serviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
        if (!service.isActive()) {
            throw new ConflictException("This service is not available at the moment");
        }

        // getReferenceById returns a proxy holding only the id: enough to set
        // a foreign key, without a SELECT on the users table.
        User user = userRepository.getReferenceById(userId);
        LocalDate today = LocalDate.now(clock);

        expireTokensFromEarlierDays(userId, user, today);

        // Rule: one active token per customer per service. This check gives
        // the friendly message; the unique index in MySQL is the real guard
        // when two requests arrive at the same instant.
        if (tokenRepository.existsByUserIdAndServiceIdAndStatusIn(userId, serviceId, ACTIVE_STATUSES)) {
            throw new ConflictException(DUPLICATE_MESSAGE);
        }

        sequenceRepository.increment(serviceId, today);
        int sequenceNo = sequenceRepository.currentValue(serviceId, today);
        String tokenNumber = "%s-%03d".formatted(service.getCode(), sequenceNo);

        Token token;
        try {
            token = tokenRepository.saveAndFlush(new Token(user, service, today, sequenceNo, tokenNumber));
        } catch (DataIntegrityViolationException ex) {
            // Lost a race against the customer's own parallel request.
            // Throwing rolls the transaction back, so the counter is not consumed.
            throw new ConflictException(DUPLICATE_MESSAGE);
        }
        historyRepository.save(new TokenStatusHistory(token, null, TokenStatus.WAITING, user, "Token generated"));
        return toResponse(token);
    }

    @Transactional
    public List<TokenResponse> getMyTokens(Long userId) {
        expireTokensFromEarlierDays(userId, userRepository.getReferenceById(userId), LocalDate.now(clock));
        return tokenRepository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public TokenResponse getMyToken(Long userId, Long tokenId) {
        expireTokensFromEarlierDays(userId, userRepository.getReferenceById(userId), LocalDate.now(clock));
        return toResponse(findOwnedToken(userId, tokenId));
    }

    /** A customer may cancel only while still waiting; once called, the counter staff decide. */
    @Transactional
    public TokenResponse cancelMyToken(Long userId, Long tokenId) {
        // Locked read: an admin may be calling this very token right now.
        // Whoever gets the lock first wins; the other then sees the new status.
        Token token = tokenRepository.findByIdForUpdate(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found"));
        requireOwner(token, userId);
        if (token.getStatus() != TokenStatus.WAITING) {
            throw new ConflictException("Only a waiting token can be cancelled; this token is "
                    + token.getStatus().name());
        }
        token.setStatus(TokenStatus.CANCELLED);
        token.setCancelledAt(Instant.now(clock));
        historyRepository.save(new TokenStatusHistory(token, TokenStatus.WAITING, TokenStatus.CANCELLED,
                token.getUser(), "Cancelled by customer"));
        // No explicit save: the token is a managed entity, so Hibernate
        // detects the change and writes the UPDATE at commit ("dirty checking").
        return toResponse(token);
    }

    // ---------- helpers ----------

    private Token findOwnedToken(Long userId, Long tokenId) {
        Token token = tokenRepository.findById(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found"));
        requireOwner(token, userId);
        return token;
    }

    private void requireOwner(Token token, Long userId) {
        if (!token.getUser().getId().equals(userId)) {
            throw new AccessDeniedException("This token belongs to another customer");
        }
    }

    /**
     * A queue lasts one day. A token still WAITING or CALLED from an earlier
     * day can never be served, and would block the customer from taking a new
     * one, so it is closed the next time its owner uses the system.
     */
    private void expireTokensFromEarlierDays(Long userId, User user, LocalDate today) {
        for (Token stale : tokenRepository.findByUserIdAndStatusInAndQueueDateBefore(userId, ACTIVE_STATUSES, today)) {
            TokenStatus previous = stale.getStatus();
            stale.setStatus(TokenStatus.CANCELLED);
            stale.setCancelledAt(Instant.now(clock));
            historyRepository.save(new TokenStatusHistory(stale, previous, TokenStatus.CANCELLED, user,
                    "Expired: queue day ended"));
        }
        // Push the UPDATEs now, so the duplicate check that follows sees them.
        tokenRepository.flush();
    }

    /** Position and wait are calculated on every read, never stored, so they cannot go stale. */
    private TokenResponse toResponse(Token token) {
        return switch (token.getStatus()) {
            case WAITING -> {
                int ahead = (int) tokenRepository.countByServiceIdAndQueueDateAndStatusAndSequenceNoLessThan(
                        token.getService().getId(), token.getQueueDate(), TokenStatus.WAITING, token.getSequenceNo());
                yield TokenResponse.from(token, ahead + 1, ahead, ahead * token.getService().getAvgServiceMinutes());
            }
            case CALLED -> TokenResponse.from(token, 0, 0, 0);
            case COMPLETED, CANCELLED, NO_SHOW -> TokenResponse.from(token, null, null, null);
        };
    }
}
