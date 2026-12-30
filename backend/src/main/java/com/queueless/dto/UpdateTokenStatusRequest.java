package com.queueless.dto;

import com.queueless.entity.TokenStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateTokenStatusRequest(

        @NotNull(message = "Status is required")
        TokenStatus status,

        @Size(max = 255, message = "Note must be at most 255 characters")
        String note) {
}
