package com.queueless.entity;

import java.util.Set;

/**
 * Token lifecycle as a small state machine:
 *
 *   WAITING -> CALLED -> COMPLETED
 *      |          |----> NO_SHOW
 *      |          '----> CANCELLED
 *      '--------------> CANCELLED
 *
 * COMPLETED, CANCELLED and NO_SHOW are final: nothing may follow them.
 */
public enum TokenStatus {
    WAITING,
    CALLED,
    COMPLETED,
    CANCELLED,
    NO_SHOW;

    /** An active token is still in the queue: waiting, or called to the counter. */
    public boolean isActive() {
        return this == WAITING || this == CALLED;
    }

    /** The statuses that may directly follow this one. */
    public Set<TokenStatus> allowedNext() {
        return switch (this) {
            case WAITING -> Set.of(CALLED, CANCELLED);
            case CALLED -> Set.of(COMPLETED, NO_SHOW, CANCELLED);
            case COMPLETED, CANCELLED, NO_SHOW -> Set.of();
        };
    }

    public boolean canTransitionTo(TokenStatus target) {
        return allowedNext().contains(target);
    }
}
