package com.queueless.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.queueless.dto.GenerateTokenRequest;
import com.queueless.dto.TokenResponse;
import com.queueless.security.AuthenticatedUser;
import com.queueless.service.TokenService;

import jakarta.validation.Valid;

/**
 * Customer token endpoints (CUSTOMER role only, see SecurityConfig).
 * The user id always comes from the verified JWT, never from the request, so a
 * customer cannot act as someone else by changing a parameter.
 */
@RestController
@RequestMapping("/api/tokens")
public class TokenController {

    private final TokenService tokenService;

    public TokenController(TokenService tokenService) {
        this.tokenService = tokenService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TokenResponse generate(@AuthenticationPrincipal AuthenticatedUser currentUser,
            @Valid @RequestBody GenerateTokenRequest request) {
        return tokenService.generateToken(currentUser.id(), request.serviceId());
    }

    @GetMapping("/my")
    public List<TokenResponse> myTokens(@AuthenticationPrincipal AuthenticatedUser currentUser) {
        return tokenService.getMyTokens(currentUser.id());
    }

    @GetMapping("/{id}")
    public TokenResponse getToken(@AuthenticationPrincipal AuthenticatedUser currentUser, @PathVariable Long id) {
        return tokenService.getMyToken(currentUser.id(), id);
    }

    // PATCH = partial update of an existing resource (only its status changes).
    @PatchMapping("/{id}/cancel")
    public TokenResponse cancel(@AuthenticationPrincipal AuthenticatedUser currentUser, @PathVariable Long id) {
        return tokenService.cancelMyToken(currentUser.id(), id);
    }
}
