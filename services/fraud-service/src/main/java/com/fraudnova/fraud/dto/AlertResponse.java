package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;

import java.time.Instant;

public record AlertResponse(
        Long id,
        String transactionId,
        String accountId,
        String severity,
        AlertStatus status,
        int finalScore,
        RiskCategory riskCategory,
        Decision decision,
        Instant createdAt) {

    public static AlertResponse from(FraudAlert alert) {
        FraudAssessment a = alert.getAssessment();
        return new AlertResponse(alert.getId(), a.getTransactionId(), a.getAccountId(), alert.getSeverity(),
                alert.getStatus(), a.getFinalScore(), a.getRiskCategory(), a.getDecision(), alert.getCreatedAt());
    }
}
