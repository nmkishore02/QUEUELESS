package com.queueless.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.queueless.dto.AdminTokenResponse;
import com.queueless.dto.TokenHistoryResponse;
import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;
import com.queueless.entity.TokenStatusHistory;
import com.queueless.entity.User;
import com.queueless.exception.ConflictException;
import com.queueless.exception.ResourceNotFoundException;
import com.queueless.repository.ServiceRepository;
import com.queueless.repository.TokenRepository;
import com.queueless.repository.TokenStatusHistoryRepository;
import com.queueless.repository.UserRepository;

/** Counter-staff operations on the queue. */
@Service
public class AdminQueueService {

    private static final List<TokenStatus> ACTIVE_STATUSES = List.of(TokenStatus.WAITING, TokenStatus.CALLED);

    private final TokenRepository tokenRepository;
    private final TokenStatusHistoryRepository historyRepository;
    private final ServiceRepository serviceRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public AdminQueueService(TokenRepository tokenRepository, TokenStatusHistoryRepository historyRepository,
            ServiceRepository serviceRepository, UserRepository userRepository, Clock clock) {
        this.tokenRepository = tokenRepository;
        this.historyRepository = historyRepository;
        this.serviceRepository = serviceRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * Tokens of one day. Defaults: today, and only active tokens (WAITING and
     * CALLED), which is what the counter screen needs.
     */
    @Transactional(readOnly = true)
    public List<AdminTokenResponse> listTokens(LocalDate date, Long serviceId, Collection<TokenStatus> statuses) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        Collection<TokenStatus> wanted = (statuses == null || statuses.isEmpty()) ? ACTIVE_STATUSES : statuses;
        return tokenRepository.findForAdmin(day, wanted, serviceId).stream().map(AdminTokenResponse::from).toList();
    }

    /**
     * Calls the customer with the lowest waiting number in today's queue.
     * The row is read with a lock, so two counters pressing "call next" at the
     * same moment are given two different customers.
     */
    @Transactional
    public AdminTokenResponse callNext(Long adminId, Long serviceId) {
        if (!serviceRepository.existsById(serviceId)) {
            throw new ResourceNotFoundException("Service not found");
        }
        Token token = tokenRepository
                .findFirstByServiceIdAndQueueDateAndStatusOrderBySequenceNoAsc(serviceId, LocalDate.now(clock),
                        TokenStatus.WAITING)
                .orElseThrow(() -> new ResourceNotFoundException("No customers are waiting for this service"));
        applyTransition(token, TokenStatus.CALLED, userRepository.getReferenceById(adminId), "Called to the counter");
        return AdminTokenResponse.from(token);
    }

    /** Completes, cancels or marks a token as no-show, if the state machine allows it. */
    @Transactional
    public AdminTokenResponse updateStatus(Long adminId, Long tokenId, TokenStatus target, String note) {
        Token token = tokenRepository.findByIdForUpdate(tokenId)
                .orElseThrow(() -> new ResourceNotFoundException("Token not found"));
        if (target == TokenStatus.CALLED) {
            // Calling out of order would let someone jump the queue.
            throw new ConflictException("A token cannot be called directly: use call-next for its service");
        }
        if (!token.getStatus().canTransitionTo(target)) {
            throw new ConflictException("A %s token cannot be changed to %s".formatted(token.getStatus(), target));
        }
        applyTransition(token, target, userRepository.getReferenceById(adminId), note);
        return AdminTokenResponse.from(token);
    }

    @Transactional(readOnly = true)
    public List<TokenHistoryResponse> getHistory(Long tokenId) {
        if (!tokenRepository.existsById(tokenId)) {
            throw new ResourceNotFoundException("Token not found");
        }
        return historyRepository.findByTokenIdOrderByChangedAtAscIdAsc(tokenId).stream()
                .map(TokenHistoryResponse::from).toList();
    }

    /** The single place where an admin changes a status: timestamp + audit row always go together. */
    private void applyTransition(Token token, TokenStatus target, User admin, String note) {
        TokenStatus previous = token.getStatus();
        Instant now = Instant.now(clock);
        token.setStatus(target);
        switch (target) {
            case CALLED -> token.setCalledAt(now);
            case COMPLETED -> token.setCompletedAt(now);
            case CANCELLED -> token.setCancelledAt(now);
            case NO_SHOW, WAITING -> { /* no dedicated column; the history row holds the time */ }
        }
        String cleanNote = (note == null || note.isBlank()) ? null : note.trim();
        historyRepository.save(new TokenStatusHistory(token, previous, target, admin, cleanNote));
    }
}
