package com.fraudnova.fraud.service;

import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.exception.ServiceUnavailableException;
import com.fraudnova.fraud.ml.MlAssistRequest;
import com.fraudnova.fraud.ml.MlAssistantResult;
import com.fraudnova.fraud.ml.MlClient;
import com.fraudnova.fraud.ml.MlExplanation;
import com.fraudnova.fraud.ml.MlFeatures;
import com.fraudnova.fraud.ml.MlRuleMatch;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Analyst-facing insight: SHAP explanation, AI-assistant advisory and model health.
 * All of it depends on the ML service, which is optional, so every failure becomes a clear HTTP 503 instead of an error page.
 * The assistant is advisory only and every use is written to the audit log.
 */
@Service
public class InsightService {

    private final FraudAssessmentRepository assessmentRepository;
    private final MlClient mlClient;
    private final AuditService auditService;
    private final boolean assistantEnabled;
    private final Duration timeout;

    public InsightService(FraudAssessmentRepository assessmentRepository, MlClient mlClient, AuditService auditService,
                          @Value("${fraud.assistant.enabled:true}") boolean assistantEnabled,
                          @Value("${fraud.ml.interactive-timeout-ms:20000}") long timeoutMs) {
        this.assessmentRepository = assessmentRepository;
        this.mlClient = mlClient;
        this.auditService = auditService;
        this.assistantEnabled = assistantEnabled;
        this.timeout = Duration.ofMillis(timeoutMs);
    }

    @Transactional(readOnly = true)
    public MlExplanation explanation(String transactionId) {
        MlFeatures features = storedFeatures(find(transactionId));
        return mlClient.explain(features, timeout).orElseThrow(() -> new ServiceUnavailableException(
                "The ML service is unavailable, so the explanation cannot be generated right now"));
    }

    /** Not read-only because the use is audited. (The ML call happens inside the transaction: fine at this scale.) */
    @Transactional
    public MlAssistantResult assistant(String transactionId, Long actorId) {
        if (!assistantEnabled) {
            throw new ServiceUnavailableException("The AI assistant is disabled (fraud.assistant.enabled=false)");
        }
        FraudAssessment a = find(transactionId);
        List<MlRuleMatch> matches = a.getRuleMatches().stream()
                .map(m -> new MlRuleMatch(m.getRuleCode(), m.getPointsAdded(), m.getDetail())).toList();
        MlAssistRequest request = new MlAssistRequest(a.getTransactionId(), a.getAccountId(), storedFeatures(a),
                a.getRuleScore(), matches, a.getFinalScore(), a.getRiskCategory().name(), a.getDecision().name(),
                a.getMlProbability() == null ? null : a.getMlProbability().doubleValue());
        MlAssistantResult result = mlClient.assist(request, timeout).orElseThrow(() -> new ServiceUnavailableException(
                "The AI assistant is unavailable right now"));
        auditService.record(actorId, "ASSISTANT_USED", "txn:" + transactionId,
                "provider=" + result.provider() + " redaction=" + result.redactionLevel());
        return result;
    }

    public Map<String, Object> modelInfo() {
        return mlClient.modelInfo(timeout).orElseThrow(() -> new ServiceUnavailableException("The ML service is unavailable"));
    }

    private FraudAssessment find(String transactionId) {
        return assessmentRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("No fraud assessment for " + transactionId));
    }

    private MlFeatures storedFeatures(FraudAssessment a) {
        if (a.getMlFeatures() == null) {
            throw new ServiceUnavailableException("The ML features were not stored for this assessment (created before they were recorded)");
        }
        return MlFeatures.fromMap(a.getMlFeatures());
    }
}
