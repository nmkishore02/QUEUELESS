package com.queueless.dto;

/** Body of a successful login. expiresIn is in seconds. */
public record AuthResponse(String token, String tokenType, long expiresIn, UserResponse user) {
}
