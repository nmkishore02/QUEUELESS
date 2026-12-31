package com.queueless.dto;

import com.queueless.validation.MaxUtf8Bytes;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/auth/register. The annotations are Bean Validation
 * constraints; they are checked when the controller parameter has @Valid.
 */
public record RegisterRequest(

        @NotBlank(message = "Full name is required")
        @Size(min = 2, max = 100, message = "Full name must be 2 to 100 characters")
        String fullName,

        // @Email alone accepts "user@localhost"; the pattern also requires a
        // dot in the domain, matching the rule the web form applies.
        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid email address")
        @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "Email must be a valid email address")
        @Size(max = 150, message = "Email must be at most 150 characters")
        String email,

        // Optional: null is allowed, but if present it must be 10 digits.
        @Pattern(regexp = "^[0-9]{10}$", message = "Phone must be exactly 10 digits")
        String phone,

        // BCrypt reads at most 72 BYTES. @Size counts characters, so the
        // byte limit needs its own constraint (see MaxUtf8Bytes).
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
        @MaxUtf8Bytes(value = 72, message = "Password is too long: accented and non-English characters count as more than one")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*[0-9]).*$",
                message = "Password must contain at least one letter and one digit")
        String password) {

    /**
     * Compact constructor: runs when Jackson builds the record, BEFORE
     * validation. Trimming here means the rules are checked against the value
     * that will actually be stored ("A " is one character, not two).
     * The password is deliberately left untouched.
     */
    public RegisterRequest {
        fullName = fullName == null ? null : fullName.trim();
        email = email == null ? null : email.trim();
        phone = (phone == null || phone.isBlank()) ? null : phone.trim();
    }
}
