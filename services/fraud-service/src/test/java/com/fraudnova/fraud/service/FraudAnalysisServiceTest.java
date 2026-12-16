package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.engine.FailedAttemptsRule;
import com.fraudnova.fraud.engine.HighAmountRule;
import com.fraudnova.fraud.engine.RuleEngine;
import com.fraudnova.fraud.engine.UnusualLocationRule;
import com.fraudnova.fraud.entity.AccountActivity;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.entity.FraudRuleEntity;
import com.fraudnova.fraud.event.FraudDecisionEvent;
import com.fraudnova.fraud.event.OutboundEvent;
import com.fraudnova.fraud.event.TransactionCreatedEvent;
import com.fraudnova.fraud.ml.MlClient;
import com.fraudnova.fraud.ml.MlPrediction;
import com.fraudnova.fraud.policy.RiskDecisionPolicy;
import com.fraudnova.fraud.policy.RiskPolicy;
import com.fraudnova.fraud.repository.AccountActivityRepository;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import com.fraudnova.fraud.repository.FraudRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FraudAnalysisServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");

    @Mock AccountActivityRepository activityRepository;
    @Mock FraudAssessmentRepository assessmentRepository;
    @Mock FraudAlertRepository alertRepository;
    @Mock FraudRuleRepository ruleRepository;
    @Mock PolicyService policyService;
    @Mock MlClient mlClient;
    @Mock ApplicationEventPublisher eventPublisher;

    private FraudAnalysisService service;

    @BeforeEach
    void setUp() {
        // real rule engine and real decision policy: only the I/O edges are mocked
        service = new FraudAnalysisService(activityRepository, assessmentRepository, alertRepository, ruleRepository,
                policyService, new RuleEngine(List.of(new HighAmountRule(), new UnusualLocationRule(), new FailedAttemptsRule())),
                new RiskDecisionPolicy(), mlClient, eventPublisher, "HIGH");

        lenient().when(assessmentRepository.findByTransactionId(any())).thenReturn(Optional.empty());
        lenient().when(activityRepository.existsByTransactionId(any())).thenReturn(false);
        lenient().when(activityRepository.findHistory(any(), any(), any(), any(), any())).thenReturn(List.of());
        lenient().when(ruleRepository.findAllByOrderByIdAsc()).thenReturn(rules(25, 20, 25));
        lenient().when(policyService.current()).thenReturn(RiskPolicy.defaults());
        lenient().when(mlClient.predict(any(), any())).thenReturn(Optional.empty());
        lenient().when(alertRepository.save(any(FraudAlert.class))).thenAnswer(inv -> {
            FraudAlert a = inv.getArgument(0);
            a.setId(5L);
            return a;
        });
    }

    private List<FraudRuleEntity> rules(int highAmountWeight, int locationWeight, int failedWeight) {
        return List.of(
                rule(1L, "HIGH_AMOUNT", highAmountWeight, Map.of("amountThreshold", 50000)),
                rule(2L, "UNUSUAL_LOCATION", locationWeight, Map.of("lookbackDays", 30)),
                rule(3L, "FAILED_ATTEMPTS", failedWeight, Map.of("windowMinutes", 60, "maxFailures", 3)));
    }

    private FraudRuleEntity rule(Long id, String code, int weight, Map<String, Object> params) {
        FraudRuleEntity r = new FraudRuleEntity();
        r.setId(id);
        r.setCode(code);
        r.setWeight(weight);
        r.setParameters(params);
        r.setEnabled(true);
        return r;
    }

    private TransactionCreatedEvent event(String amount, String country) {
        return new TransactionCreatedEvent("TXN-1", "ACC-1", new BigDecimal(amount), "INR", "GROCERY", country,
                "City", "dev-1", "WEB", "SUCCESS", NOW);
    }

    private AccountActivity pastIndia() {
        AccountActivity a = new AccountActivity();
        a.setTransactionId("TXN-OLD");
        a.setAccountId("ACC-1");
        a.setAmount(new BigDecimal("100.00"));
        a.setCountry("IN");
        a.setCity("City");
        a.setDeviceId("dev-1");
        a.setPaymentStatus("SUCCESS");
        a.setOccurredAt(NOW.minusSeconds(2 * 86400));
        return a;
    }

    private FraudAssessment savedAssessment() {
        ArgumentCaptor<FraudAssessment> captor = ArgumentCaptor.forClass(FraudAssessment.class);
        verify(assessmentRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void cleanTransactionIsAllowedWithoutAlert() {
        service.analyze(event("500.00", "IN"));

        FraudAssessment a = savedAssessment();
        assertEquals(0, a.getRuleScore());
        assertEquals(RiskCategory.LOW, a.getRiskCategory());
        assertEquals(Decision.ALLOW, a.getDecision());
        assertFalse(a.isMlAvailable());
        assertNull(a.getMlProbability());
        assertEquals(500.0, a.getMlFeatures().get("amount"));   // stored even though ML gave no opinion
        verify(alertRepository, never()).save(any());

        ArgumentCaptor<OutboundEvent> events = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(eventPublisher, times(1)).publishEvent(events.capture());
        assertEquals("fraud.decision", events.getValue().topic());
        assertEquals("TXN-1", events.getValue().key());
        assertEquals("ALLOW", ((FraudDecisionEvent) events.getValue().envelope().payload()).decision());
    }

    @Test
    void ruleMatchesAndMlAreBlendedAndHighRiskRaisesAnAlert() {
        lenient().when(activityRepository.findHistory(any(), any(), any(), any(), any())).thenReturn(List.of(pastIndia()));
        lenient().when(mlClient.predict(any(), any())).thenReturn(Optional.of(new MlPrediction(0.95, "FRAUD", "v1.0.0")));

        service.analyze(event("90000.00", "RU")); // HIGH_AMOUNT 25 + UNUSUAL_LOCATION 20 = 45; 0.6*45 + 0.4*95 = 65

        FraudAssessment a = savedAssessment();
        assertEquals(45, a.getRuleScore());
        assertEquals(65, a.getFinalScore());
        assertEquals(RiskCategory.HIGH, a.getRiskCategory());
        assertEquals(Decision.REVIEW, a.getDecision());
        assertTrue(a.isMlAvailable());
        assertEquals(new BigDecimal("0.9500"), a.getMlProbability());
        assertEquals("v1.0.0", a.getMlModelVersion());
        assertEquals(2, a.getRuleMatches().size());
        assertTrue(a.getExplanation().contains("HIGH_AMOUNT"));
        assertEquals(90000.0, a.getMlFeatures().get("amount"));
        assertEquals(true, a.getMlFeatures().get("countryMismatch"));

        verify(alertRepository).save(any(FraudAlert.class));
        verify(eventPublisher, times(2)).publishEvent(any(OutboundEvent.class)); // decision + alert
    }

    @Test
    void strongRuleSignalBlocksEvenWhenMlIsUnavailable() {
        lenient().when(ruleRepository.findAllByOrderByIdAsc()).thenReturn(rules(70, 20, 25));
        lenient().when(activityRepository.findHistory(any(), any(), any(), any(), any())).thenReturn(List.of(pastIndia()));

        service.analyze(event("90000.00", "RU")); // 70 + 20 = 90 -> CRITICAL -> BLOCK

        FraudAssessment a = savedAssessment();
        assertEquals(90, a.getFinalScore());
        assertEquals(Decision.BLOCK, a.getDecision());
        assertFalse(a.isMlAvailable());
        assertTrue(a.getExplanation().contains("ML service unavailable"));
    }

    @Test
    void mlIsNotCalledWhenDisabledByPolicy() {
        lenient().when(policyService.current()).thenReturn(
                new RiskPolicy(0.6, 0.4, 30, 60, 80, RiskCategory.MEDIUM, RiskCategory.CRITICAL, false, 2000));

        service.analyze(event("500.00", "IN"));

        verify(mlClient, never()).predict(any(), any());
        assertTrue(savedAssessment().getExplanation().contains("ML disabled by policy"));
    }

    @Test
    void duplicateEventRepublishesTheStoredDecisionAndChangesNothing() {
        FraudAssessment existing = new FraudAssessment();
        existing.setTransactionId("TXN-1");
        existing.setFinalScore(10);
        existing.setRiskCategory(RiskCategory.LOW);
        existing.setDecision(Decision.ALLOW);
        existing.setExplanation("earlier result");
        lenient().when(assessmentRepository.findByTransactionId("TXN-1")).thenReturn(Optional.of(existing));

        service.analyze(event("500.00", "IN"));

        verify(assessmentRepository, never()).save(any());
        verify(activityRepository, never()).save(any());
        verify(alertRepository, never()).save(any());
        verify(eventPublisher, times(1)).publishEvent(any(OutboundEvent.class));
    }
}
