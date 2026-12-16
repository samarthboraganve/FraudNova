package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.ml.MlAssistantResult;
import com.fraudnova.fraud.ml.MlExplanation;
import com.fraudnova.fraud.security.AuthenticatedUser;
import com.fraudnova.fraud.service.InsightService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud")
public class InsightController {

    private final InsightService insightService;

    public InsightController(InsightService insightService) {
        this.insightService = insightService;
    }

    @GetMapping("/assessments/{transactionId}/explanation")
    public MlExplanation explanation(@PathVariable String transactionId) {
        return insightService.explanation(transactionId);
    }

    @PostMapping("/assessments/{transactionId}/assistant")
    public MlAssistantResult assistant(@PathVariable String transactionId, @AuthenticationPrincipal AuthenticatedUser me) {
        return insightService.assistant(transactionId, me.userId());
    }

    @GetMapping("/model")
    public Map<String, Object> model() {
        return insightService.modelInfo();
    }
}
