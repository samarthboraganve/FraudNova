package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.AssessmentResponse;
import com.fraudnova.fraud.service.AssessmentService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/assessments")
public class AssessmentController {

    private final AssessmentService assessmentService;

    public AssessmentController(AssessmentService assessmentService) {
        this.assessmentService = assessmentService;
    }

    @GetMapping("/{transactionId}")
    public AssessmentResponse get(@PathVariable String transactionId) {
        return assessmentService.getByTransactionId(transactionId);
    }
}
