package com.queueless.dto;

import java.time.Instant;
import java.time.LocalDate;

import com.queueless.entity.Token;
import com.queueless.entity.TokenStatus;

/**
 * A token with its live queue information.
 *
 * position / tokensAhead / estimatedWaitMinutes:
 *   WAITING  -> position 1 means "next to be called"
 *   CALLED   -> position 0, wait 0 ("it is your turn")
 *   finished -> null (the token is no longer in the queue)
 */
public record TokenResponse(Long id, String tokenNumber, Long serviceId, String serviceName, TokenStatus status,
                            LocalDate queueDate, Integer position, Integer tokensAhead, Integer estimatedWaitMinutes,
                            Instant createdAt, Instant calledAt, Instant completedAt, Instant cancelledAt) {

    public static TokenResponse from(Token token, Integer position, Integer tokensAhead, Integer estimatedWaitMinutes) {
        return new TokenResponse(token.getId(), token.getTokenNumber(), token.getService().getId(),
                token.getService().getName(), token.getStatus(), token.getQueueDate(), position, tokensAhead,
                estimatedWaitMinutes, token.getCreatedAt(), token.getCalledAt(), token.getCompletedAt(),
                token.getCancelledAt());
    }
}
