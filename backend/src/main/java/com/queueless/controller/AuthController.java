package com.queueless.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.queueless.dto.AuthResponse;
import com.queueless.dto.LoginRequest;
import com.queueless.dto.RegisterRequest;
import com.queueless.dto.UserResponse;
import com.queueless.security.AuthenticatedUser;
import com.queueless.service.AuthService;

import jakarta.validation.Valid;

/**
 * Thin controller: map HTTP to a service call and choose the status code.
 * No business rules live here.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // @Valid triggers the constraints on RegisterRequest. If any fails, the
    // method body never runs and GlobalExceptionHandler returns 400.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return authService.getProfile(currentUser.id());
    }
}
