package com.queueless.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GenerateTokenRequest(

        @NotNull(message = "Service is required")
        @Positive(message = "Service id must be a positive number")
        Long serviceId) {
}
