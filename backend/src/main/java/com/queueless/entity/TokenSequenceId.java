package com.queueless.entity;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * Composite primary key of token_sequences: (service_id, queue_date).
 * A record gives the equals/hashCode that JPA requires for key classes.
 */
public record TokenSequenceId(Long serviceId, LocalDate queueDate) implements Serializable {
}
