package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.entity.AssessmentRuleMatch;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.exception.ServiceUnavailableException;
import com.fraudnova.fraud.ml.MlAssistRequest;
import com.fraudnova.fraud.ml.MlAssistantResult;
import com.fraudnova.fraud.ml.MlClient;
import com.fraudnova.fraud.ml.MlExplanation;
import com.fraudnova.fraud.ml.MlFeatures;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InsightServiceTest {

    @Mock FraudAssessmentRepository assessmentRepository;
    @Mock MlClient mlClient;
    @Mock AuditService auditService;

    private final MlFeatures features = new MlFeatures(90000.0, 12.4, 3, 5, 6, 7, 9, 3, true, true, "ELECTRONICS");
    private InsightService service;

    @BeforeEach
    void setUp() {
        service = new InsightService(assessmentRepository, mlClient, auditService, true, 1000);
    }

    private FraudAssessment assessment(boolean withFeatures) {
        FraudAssessment a = new FraudAssessment();
        a.setTransactionId("TXN-1");
        a.setAccountId("ACC-1");
        a.setRuleScore(45);
        a.setFinalScore(72);
        a.setRiskCategory(RiskCategory.HIGH);
        a.setDecision(Decision.REVIEW);
        a.setMlProbability(new BigDecimal("0.9100"));
        a.setMlFeatures(withFeatures ? features.toMap() : null);
        AssessmentRuleMatch match = new AssessmentRuleMatch();
        match.setRuleCode("HIGH_AMOUNT");
        match.setPointsAdded(25);
        match.setDetail("Amount too high");
        a.getRuleMatches().add(match);
        return a;
    }

    private MlAssistantResult result() {
        return new MlAssistantResult("template", "STANDARD", null, "narrative", List.of("f"), List.of("s"), "d", "2026-11-25T10:00:00Z", null);
    }

    @Test
    void explanationSendsTheStoredFeaturesToTheMlService() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(true)));
        MlExplanation expected = new MlExplanation(-9.2, 0.0001, 7.3, 0.999, "log-odds", "v1.0.0", List.of());
        when(mlClient.explain(any(), any())).thenReturn(Optional.of(expected));

        assertEquals(expected, service.explanation("TXN-1"));

        ArgumentCaptor<MlFeatures> captor = ArgumentCaptor.forClass(MlFeatures.class);
        verify(mlClient).explain(captor.capture(), any());
        assertEquals(features, captor.getValue());
    }

    @Test
    void explanationIs503WhenTheMlServiceIsDown() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(true)));
        when(mlClient.explain(any(), any())).thenReturn(Optional.empty());
        assertThrows(ServiceUnavailableException.class, () -> service.explanation("TXN-1"));
    }

    @Test
    void unknownTransactionIs404() {
        when(assessmentRepository.findByTransactionId("TXN-X")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.explanation("TXN-X"));
    }

    @Test
    void assessmentsWithoutStoredFeaturesAreReportedClearly() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(false)));
        ServiceUnavailableException ex = assertThrows(ServiceUnavailableException.class, () -> service.explanation("TXN-1"));
        assertEquals(true, ex.getMessage().contains("not stored"));
    }

    @Test
    void assistantRequestContainsScoresRulesAndFeaturesOnly() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(true)));
        when(mlClient.assist(any(), any())).thenReturn(Optional.of(result()));

        service.assistant("TXN-1", 7L);

        ArgumentCaptor<MlAssistRequest> captor = ArgumentCaptor.forClass(MlAssistRequest.class);
        verify(mlClient).assist(captor.capture(), any());
        MlAssistRequest sent = captor.getValue();
        assertEquals("TXN-1", sent.transactionId());
        assertEquals(72, sent.finalScore());
        assertEquals("HIGH", sent.riskCategory());
        assertEquals("REVIEW", sent.decision());
        assertEquals(0.91, sent.mlProbability());
        assertEquals("HIGH_AMOUNT", sent.ruleMatches().get(0).ruleCode());
        assertEquals(features, sent.features());
    }

    @Test
    void everyAssistantUseIsAudited() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(true)));
        when(mlClient.assist(any(), any())).thenReturn(Optional.of(result()));

        service.assistant("TXN-1", 7L);

        verify(auditService).record(7L, "ASSISTANT_USED", "txn:TXN-1", "provider=template redaction=STANDARD");
    }

    @Test
    void disabledAssistantNeverCallsTheMlService() {
        InsightService disabled = new InsightService(assessmentRepository, mlClient, auditService, false, 1000);
        assertThrows(ServiceUnavailableException.class, () -> disabled.assistant("TXN-1", 7L));
        verify(mlClient, never()).assist(any(), any());
    }

    @Test
    void failedAssistantCallIsNotAuditedAndIs503() {
        when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(assessment(true)));
        when(mlClient.assist(any(), any())).thenReturn(Optional.empty());
        assertThrows(ServiceUnavailableException.class, () -> service.assistant("TXN-1", 7L));
        verify(auditService, never()).record(any(), any(), any(), any());
    }

    @Test
    void modelInfoIsPassedThroughOrReportedUnavailable() {
        when(mlClient.modelInfo(any())).thenReturn(Optional.of(Map.of("modelVersion", "v1.0.0")));
        assertEquals("v1.0.0", service.modelInfo().get("modelVersion"));
        when(mlClient.modelInfo(any())).thenReturn(Optional.empty());
        assertThrows(ServiceUnavailableException.class, () -> service.modelInfo());
    }
}
