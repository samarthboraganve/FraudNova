package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.AnalyticsSummary;
import com.fraudnova.fraud.service.AnalyticsService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public AnalyticsSummary summary() {
        return analyticsService.summary();
    }
}
