package com.queueless.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;

import com.queueless.entity.ServiceEntity;
import com.queueless.entity.Token;
import com.queueless.entity.TokenSequence;
import com.queueless.entity.TokenSequenceId;
import com.queueless.entity.TokenStatus;
import com.queueless.entity.TokenStatusHistory;
import com.queueless.entity.User;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TokenRepositoryTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);
    private static final List<TokenStatus> ACTIVE = List.of(TokenStatus.WAITING, TokenStatus.CALLED);

    @Autowired private UserRepository userRepository;
    @Autowired private ServiceRepository serviceRepository;
    @Autowired private TokenRepository tokenRepository;
    @Autowired private TokenStatusHistoryRepository historyRepository;
    @Autowired private TokenSequenceRepository sequenceRepository;

    private User alice;
    private User bob;
    private ServiceEntity service;

    @BeforeEach
    void setUp() {
        alice = userRepository.saveAndFlush(RepositoryTestSupport.customer());
        bob = userRepository.saveAndFlush(RepositoryTestSupport.customer());
        service = serviceRepository.saveAndFlush(RepositoryTestSupport.service());
    }

    private Token token(User user, int sequence) {
        return new Token(user, service, TODAY, sequence, service.getCode() + "-" + sequence);
    }

    @Test
    void savesTokenAsWaiting() {
        Token saved = tokenRepository.saveAndFlush(token(alice, 1));

        assertNotNull(saved.getId());
        assertEquals(TokenStatus.WAITING, saved.getStatus());
        assertNotNull(saved.getCreatedAt());
        assertTrue(tokenRepository.existsByUserIdAndServiceIdAndStatusIn(alice.getId(), service.getId(), ACTIVE));
        assertEquals(1, tokenRepository.findByUserIdOrderByCreatedAtDesc(alice.getId()).size());
    }

    @Test
    void databaseRejectsSecondActiveTokenForSameCustomerAndService() {
        tokenRepository.saveAndFlush(token(alice, 1));

        assertThrows(DataIntegrityViolationException.class, () -> tokenRepository.saveAndFlush(token(alice, 2)));
    }

    @Test
    void newTokenIsAllowedAfterPreviousOneIsCancelled() {
        Token first = tokenRepository.saveAndFlush(token(alice, 1));
        first.setStatus(TokenStatus.CANCELLED);
        first.setCancelledAt(Instant.now());
        tokenRepository.saveAndFlush(first);

        Token second = tokenRepository.saveAndFlush(token(alice, 2));

        assertNotNull(second.getId());
        assertFalse(first.getStatus().isActive());
    }

    @Test
    void differentCustomersCanHoldActiveTokensForSameService() {
        tokenRepository.saveAndFlush(token(alice, 1));
        Token bobs = tokenRepository.saveAndFlush(token(bob, 2));

        assertNotNull(bobs.getId());
    }

    @Test
    void databaseRejectsSameNumberTwiceForSameServiceAndDay() {
        tokenRepository.saveAndFlush(token(alice, 1));

        assertThrows(DataIntegrityViolationException.class, () -> tokenRepository.saveAndFlush(token(bob, 1)));
    }

    @Test
    void storesStatusHistoryInOrder() {
        Token saved = tokenRepository.saveAndFlush(token(alice, 1));
        historyRepository.saveAndFlush(new TokenStatusHistory(saved, null, TokenStatus.WAITING, alice, "created"));
        historyRepository.saveAndFlush(new TokenStatusHistory(saved, TokenStatus.WAITING, TokenStatus.CANCELLED, alice, null));

        List<TokenStatusHistory> history = historyRepository.findByTokenIdOrderByChangedAtAsc(saved.getId());

        assertEquals(2, history.size());
        assertEquals(TokenStatus.WAITING, history.get(0).getToStatus());
        assertEquals(TokenStatus.CANCELLED, history.get(1).getToStatus());
    }

    @Test
    void sequenceCounterIsStoredPerServiceAndDay() {
        TokenSequence sequence = new TokenSequence(service.getId(), TODAY);
        assertEquals(1, sequence.next());
        assertEquals(2, sequence.next());
        sequenceRepository.saveAndFlush(sequence);

        TokenSequence found = sequenceRepository.findById(new TokenSequenceId(service.getId(), TODAY)).orElseThrow();
        assertEquals(2, found.getLastSequence());
        assertTrue(sequenceRepository.findById(new TokenSequenceId(service.getId(), TODAY.plusDays(1))).isEmpty());
    }
}
