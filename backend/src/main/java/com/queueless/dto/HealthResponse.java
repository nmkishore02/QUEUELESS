package com.queueless.dto;

import java.time.Instant;

/**
 * Response body of GET /api/health.
 *
 * A Java record is an immutable data carrier: the compiler generates the
 * constructor, accessors, equals, hashCode and toString. Spring serialises it
 * to JSON using the component names as field names.
 */
public record HealthResponse(String status, String database, Instant timestamp) {
}
