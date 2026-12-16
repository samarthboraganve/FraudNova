package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.entity.CaseVerdict;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.entity.InvestigationCase;

import java.time.Instant;
import java.util.List;

public record CaseResponse(
        Long id,
        Long alertId,
        String transactionId,
        String severity,
        int finalScore,
        RiskCategory riskCategory,
        Long assignedAnalystId,
        CaseVerdict verdict,
        Instant openedAt,
        Instant closedAt,
        List<CaseNoteResponse> notes) {

    public static CaseResponse from(InvestigationCase c) {
        FraudAlert alert = c.getAlert();
        FraudAssessment a = alert.getAssessment();
        return new CaseResponse(c.getId(), alert.getId(), a.getTransactionId(), alert.getSeverity(), a.getFinalScore(),
                a.getRiskCategory(), c.getAssignedAnalystId(), c.getVerdict(), c.getOpenedAt(), c.getClosedAt(),
                c.getNotes().stream().map(CaseNoteResponse::from).toList());
    }
}
