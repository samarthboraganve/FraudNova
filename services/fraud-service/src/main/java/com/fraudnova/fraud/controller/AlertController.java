package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.AlertResponse;
import com.fraudnova.fraud.dto.AlertStatusRequest;
import com.fraudnova.fraud.dto.PageResponse;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.security.AuthenticatedUser;
import com.fraudnova.fraud.service.AlertService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    public PageResponse<AlertResponse> list(@RequestParam(required = false) AlertStatus status,
                                            @RequestParam(required = false) String severity,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return alertService.list(status, severity, pageable);
    }

    @GetMapping("/{id}")
    public AlertResponse get(@PathVariable Long id) {
        return alertService.get(id);
    }

    @PatchMapping("/{id}/status")
    public AlertResponse updateStatus(@PathVariable Long id, @Valid @RequestBody AlertStatusRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser me) {
        return alertService.updateStatus(id, request.status(), me.userId());
    }
}
