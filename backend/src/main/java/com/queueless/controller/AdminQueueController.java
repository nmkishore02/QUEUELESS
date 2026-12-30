package com.queueless.controller;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.queueless.dto.AdminTokenResponse;
import com.queueless.dto.StatsResponse;
import com.queueless.dto.TokenHistoryResponse;
import com.queueless.dto.UpdateTokenStatusRequest;
import com.queueless.entity.TokenStatus;
import com.queueless.security.AuthenticatedUser;
import com.queueless.service.AdminQueueService;
import com.queueless.service.StatsService;

import jakarta.validation.Valid;

/** Queue operations for counter staff. Everything under /api/admin requires the ADMIN role. */
@RestController
@RequestMapping("/api/admin")
public class AdminQueueController {

    private final AdminQueueService adminQueueService;
    private final StatsService statsService;

    public AdminQueueController(AdminQueueService adminQueueService, StatsService statsService) {
        this.adminQueueService = adminQueueService;
        this.statsService = statsService;
    }

    /**
     * GET /api/admin/tokens?serviceId=2&status=WAITING&status=CALLED&date=2026-12-30
     * All filters are optional: by default today's active tokens of every service.
     */
    @GetMapping("/tokens")
    public List<AdminTokenResponse> listTokens(
            @RequestParam(required = false) Long serviceId,
            @RequestParam(name = "status", required = false) List<TokenStatus> statuses,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return adminQueueService.listTokens(date, serviceId, statuses);
    }

    @PostMapping("/services/{serviceId}/call-next")
    public AdminTokenResponse callNext(@AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long serviceId) {
        return adminQueueService.callNext(admin.id(), serviceId);
    }

    @PatchMapping("/tokens/{id}/status")
    public AdminTokenResponse updateStatus(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable Long id,
            @Valid @RequestBody UpdateTokenStatusRequest request) {
        return adminQueueService.updateStatus(admin.id(), id, request.status(), request.note());
    }

    @GetMapping("/tokens/{id}/history")
    public List<TokenHistoryResponse> history(@PathVariable Long id) {
        return adminQueueService.getHistory(id);
    }

    @GetMapping("/stats")
    public StatsResponse stats(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return statsService.getStats(date);
    }
}
