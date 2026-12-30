package com.queueless.entity;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Per-service, per-day counter holding the last token number issued. */
@Entity
@Table(name = "token_sequences")
@IdClass(TokenSequenceId.class)
public class TokenSequence {

    @Id
    @Column(name = "service_id", nullable = false)
    private Long serviceId;

    @Id
    @Column(name = "queue_date", nullable = false)
    private LocalDate queueDate;

    @Column(name = "last_sequence", nullable = false)
    private int lastSequence;

    protected TokenSequence() {
    }

    public TokenSequence(Long serviceId, LocalDate queueDate) {
        this.serviceId = serviceId;
        this.queueDate = queueDate;
        this.lastSequence = 0;
    }

    /** Advances the counter and returns the new number. */
    public int next() {
        lastSequence++;
        return lastSequence;
    }

    public Long getServiceId() { return serviceId; }
    public LocalDate getQueueDate() { return queueDate; }
    public int getLastSequence() { return lastSequence; }
}
