package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** alertId / alertStatus are null when the assessment did not raise an alert. */
public record AssessmentResponse(
        String transactionId,
        String accountId,
        int ruleScore,
        BigDecimal mlProbability,
        String mlModelVersion,
        boolean mlAvailable,
        int finalScore,
        RiskCategory riskCategory,
        Decision decision,
        String explanation,
        Instant detectedAt,
        List<RuleMatchResponse> ruleMatches,
        Long alertId,
        AlertStatus alertStatus) {

    public static AssessmentResponse from(FraudAssessment a, FraudAlert alert) {
        List<RuleMatchResponse> matches = a.getRuleMatches().stream()
                .map(m -> new RuleMatchResponse(m.getRuleCode(), m.getPointsAdded(), m.getDetail()))
                .toList();
        return new AssessmentResponse(a.getTransactionId(), a.getAccountId(), a.getRuleScore(), a.getMlProbability(),
                a.getMlModelVersion(), a.isMlAvailable(), a.getFinalScore(), a.getRiskCategory(), a.getDecision(),
                a.getExplanation(), a.getDetectedAt(), matches,
                alert == null ? null : alert.getId(), alert == null ? null : alert.getStatus());
    }
}
