package com.queueless.dto;

import java.time.Instant;

import com.queueless.entity.TokenStatus;
import com.queueless.entity.TokenStatusHistory;

public record TokenHistoryResponse(TokenStatus fromStatus, TokenStatus toStatus, String changedBy, Instant changedAt,
                                   String note) {

    public static TokenHistoryResponse from(TokenStatusHistory history) {
        return new TokenHistoryResponse(history.getFromStatus(), history.getToStatus(),
                history.getChangedBy().getFullName(), history.getChangedAt(), history.getNote());
    }
}
