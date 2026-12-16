package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.RuleResponse;
import com.fraudnova.fraud.dto.UpdateRuleRequest;
import com.fraudnova.fraud.security.AuthenticatedUser;
import com.fraudnova.fraud.service.RuleService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/rules")
public class RuleController {

    private final RuleService ruleService;

    public RuleController(RuleService ruleService) {
        this.ruleService = ruleService;
    }

    @GetMapping
    public List<RuleResponse> list() {
        return ruleService.list();
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public RuleResponse update(@PathVariable Long id, @Valid @RequestBody UpdateRuleRequest request,
                               @AuthenticationPrincipal AuthenticatedUser me) {
        return ruleService.update(id, request, me.userId());
    }
}
