package com.queueless.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** The state machine checked exhaustively: all 25 from/to combinations. */
class TokenStatusTest {

    // A parameterized test runs once per row; each row is one test case.
    @ParameterizedTest(name = "{0} -> {1} allowed")
    @CsvSource({
            "WAITING, CALLED",
            "WAITING, CANCELLED",
            "CALLED,  COMPLETED",
            "CALLED,  NO_SHOW",
            "CALLED,  CANCELLED"
    })
    void allowedTransitions(TokenStatus from, TokenStatus to) {
        assertTrue(from.canTransitionTo(to));
    }

    @ParameterizedTest(name = "{0} -> {1} rejected")
    @CsvSource({
            "WAITING, WAITING", "WAITING, COMPLETED", "WAITING, NO_SHOW",
            "CALLED, CALLED", "CALLED, WAITING",
            "COMPLETED, WAITING", "COMPLETED, CALLED", "COMPLETED, COMPLETED", "COMPLETED, CANCELLED", "COMPLETED, NO_SHOW",
            "CANCELLED, WAITING", "CANCELLED, CALLED", "CANCELLED, COMPLETED", "CANCELLED, CANCELLED", "CANCELLED, NO_SHOW",
            "NO_SHOW, WAITING", "NO_SHOW, CALLED", "NO_SHOW, COMPLETED", "NO_SHOW, CANCELLED", "NO_SHOW, NO_SHOW"
    })
    void rejectedTransitions(TokenStatus from, TokenStatus to) {
        assertFalse(from.canTransitionTo(to));
    }

    @ParameterizedTest
    @EnumSource(value = TokenStatus.class, names = {"COMPLETED", "CANCELLED", "NO_SHOW"})
    void finalStatusesAllowNothingAndAreNotActive(TokenStatus status) {
        assertEquals(Set.of(), status.allowedNext());
        assertFalse(status.isActive());
    }

    @Test
    void waitingAndCalledAreActive() {
        assertTrue(TokenStatus.WAITING.isActive());
        assertTrue(TokenStatus.CALLED.isActive());
    }
}
