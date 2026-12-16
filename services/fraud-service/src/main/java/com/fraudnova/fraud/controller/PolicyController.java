package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.PolicyRequest;
import com.fraudnova.fraud.policy.RiskPolicy;
import com.fraudnova.fraud.security.AuthenticatedUser;
import com.fraudnova.fraud.service.PolicyService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/policy")
public class PolicyController {

    private final PolicyService policyService;

    public PolicyController(PolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping
    public RiskPolicy get() {
        return policyService.current();
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public RiskPolicy update(@Valid @RequestBody PolicyRequest request, @AuthenticationPrincipal AuthenticatedUser me) {
        return policyService.update(request, me.userId());
    }
}
