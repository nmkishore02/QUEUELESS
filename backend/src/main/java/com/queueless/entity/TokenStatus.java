package com.queueless.entity;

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
}
