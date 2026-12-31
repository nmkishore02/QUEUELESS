package com.queueless.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body for creating or editing a service. active is optional (defaults to true on create). */
public record ServiceRequest(

        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 100, message = "Name must be 2 to 100 characters")
        String name,

        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z]{1,5}$", message = "Code must be 1 to 5 letters")
        String code,

        @Size(max = 255, message = "Description must be at most 255 characters")
        String description,

        @NotNull(message = "Average service minutes is required")
        @Min(value = 1, message = "Average service minutes must be at least 1")
        @Max(value = 240, message = "Average service minutes must be at most 240")
        Integer avgServiceMinutes,

        Boolean active) {

    /** Trim before validation, so the rules apply to the values that are stored. */
    public ServiceRequest {
        name = name == null ? null : name.trim();
        code = code == null ? null : code.trim();
        description = description == null ? null : description.trim();
    }
}
