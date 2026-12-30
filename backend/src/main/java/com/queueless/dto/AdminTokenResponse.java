package com.queueless.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;

/** A token as the counter staff see it: includes who the customer is. */
public record AdminTokenResponse(Long id, String tokenNumber, int sequenceNo, Long serviceId, String serviceName,
                                 Long customerId, String customerName, String customerEmail, String customerPhone,
                                 TokenStatus status, LocalDate queueDate, Instant createdAt, Instant calledAt,
                                 Instant completedAt, Instant cancelledAt) {

    public static AdminTokenResponse from(Token token) {
        return new AdminTokenResponse(token.getId(), token.getTokenNumber(), token.getSequenceNo(),
                token.getService().getId(), token.getService().getName(), token.getUser().getId(),
                token.getUser().getFullName(), token.getUser().getEmail(), token.getUser().getPhone(),
                token.getStatus(), token.getQueueDate(), token.getCreatedAt(), token.getCalledAt(),
                token.getCompletedAt(), token.getCancelledAt());
    }
}
