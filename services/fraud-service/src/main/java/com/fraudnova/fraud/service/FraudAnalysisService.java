package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleEvaluation;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.domain.TransactionFacts;
import com.fraudnova.fraud.engine.RuleEngine;
import com.fraudnova.fraud.entity.AccountActivity;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.AssessmentRuleMatch;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.entity.FraudRuleEntity;
import com.fraudnova.fraud.event.EventEnvelope;
import com.fraudnova.fraud.event.FraudAlertEvent;
import com.fraudnova.fraud.event.FraudDecisionEvent;
import com.fraudnova.fraud.event.OutboundEvent;
import com.fraudnova.fraud.event.Topics;
import com.fraudnova.fraud.event.TransactionCreatedEvent;
import com.fraudnova.fraud.ml.FeatureExtractor;
import com.fraudnova.fraud.ml.MlClient;
import com.fraudnova.fraud.ml.MlFeatures;
import com.fraudnova.fraud.ml.MlPrediction;
import com.fraudnova.fraud.policy.ExplanationBuilder;
import com.fraudnova.fraud.policy.PolicyResult;
import com.fraudnova.fraud.policy.RiskDecisionPolicy;
import com.fraudnova.fraud.policy.RiskPolicy;
import com.fraudnova.fraud.repository.AccountActivityRepository;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import com.fraudnova.fraud.repository.FraudRuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The heart of the system: turns a TransactionCreated event into a stored assessment, a decision event and,
 * for risky transactions, an alert. The whole method is one database transaction; Kafka messages are sent
 * only after it commits (see KafkaEventPublisher).
 */
@Service
public class FraudAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(FraudAnalysisService.class);
    private static final int HISTORY_DAYS = 30;
    private static final int HISTORY_LIMIT = 500;

    private final AccountActivityRepository activityRepository;
    private final FraudAssessmentRepository assessmentRepository;
    private final FraudAlertRepository alertRepository;
    private final FraudRuleRepository ruleRepository;
    private final PolicyService policyService;
    private final RuleEngine ruleEngine;
    private final RiskDecisionPolicy decisionPolicy;
    private final MlClient mlClient;
    private final ApplicationEventPublisher eventPublisher;
    private final RiskCategory alertMinCategory;

    public FraudAnalysisService(AccountActivityRepository activityRepository,
                                FraudAssessmentRepository assessmentRepository,
                                FraudAlertRepository alertRepository,
                                FraudRuleRepository ruleRepository,
                                PolicyService policyService,
                                RuleEngine ruleEngine,
                                RiskDecisionPolicy decisionPolicy,
                                MlClient mlClient,
                                ApplicationEventPublisher eventPublisher,
                                @Value("${fraud.alert.min-category:HIGH}") String alertMinCategory) {
        this.activityRepository = activityRepository;
        this.assessmentRepository = assessmentRepository;
        this.alertRepository = alertRepository;
        this.ruleRepository = ruleRepository;
        this.policyService = policyService;
        this.ruleEngine = ruleEngine;
        this.decisionPolicy = decisionPolicy;
        this.mlClient = mlClient;
        this.eventPublisher = eventPublisher;
        this.alertMinCategory = RiskCategory.valueOf(alertMinCategory.trim().toUpperCase());
    }

    @Transactional
    public void analyze(TransactionCreatedEvent event) {
        // 1. Idempotency: Kafka delivers at least once. A repeat re-announces the stored decision and stops.
        Optional<FraudAssessment> existing = assessmentRepository.findByTransactionId(event.transactionId());
        if (existing.isPresent()) {
            log.info("Transaction {} already assessed; re-publishing its decision", event.transactionId());
            publishDecision(existing.get());
            return;
        }

        // 2. Remember this transaction in our own history table (used by later transactions' rules).
        Instant occurredAt = event.occurredAt() == null ? Instant.now() : event.occurredAt();
        if (!activityRepository.existsByTransactionId(event.transactionId())) {
            activityRepository.save(toActivity(event, occurredAt));
        }

        // 3. Rules
        TransactionFacts facts = new TransactionFacts(event.transactionId(), event.accountId(), event.amount(),
                event.country(), event.city(), event.deviceId(), event.paymentStatus(), event.merchantCategory(), occurredAt);
        List<ActivityRecord> history = activityRepository.findHistory(event.accountId(),
                        occurredAt.minus(Duration.ofDays(HISTORY_DAYS)), occurredAt, event.transactionId(),
                        PageRequest.of(0, HISTORY_LIMIT)).stream()
                .map(a -> new ActivityRecord(a.getTransactionId(), a.getAmount(), a.getCountry(), a.getCity(),
                        a.getDeviceId(), a.getPaymentStatus(), a.getOccurredAt()))
                .toList();
        List<FraudRuleEntity> ruleEntities = ruleRepository.findAllByOrderByIdAsc();
        List<RuleConfig> configs = ruleEntities.stream()
                .map(r -> new RuleConfig(r.getCode(), r.getWeight(), r.getParameters(), r.isEnabled()))
                .toList();
        RuleEvaluation rules = ruleEngine.evaluate(facts, history, configs);

        // 4. ML (optional signal; failure means "no opinion", never an error)
        RiskPolicy policy = policyService.current();
        MlFeatures features = FeatureExtractor.extract(facts, history);   // always computed and stored (explanations need it)
        Optional<MlPrediction> prediction = policy.mlEnabled()
                ? mlClient.predict(features, Duration.ofMillis(policy.mlTimeoutMs()))
                : Optional.empty();
        Double probability = prediction.map(MlPrediction::fraudProbability).orElse(null);
        String modelVersion = prediction.map(MlPrediction::modelVersion).orElse(null);

        // 5. Decision policy
        PolicyResult result = decisionPolicy.decide(rules.score(), probability, policy);
        String explanation = ExplanationBuilder.build(rules, probability, modelVersion, policy.mlEnabled(), result);

        // 6. Persist the assessment with its rule matches
        FraudAssessment assessment = new FraudAssessment();
        assessment.setTransactionId(event.transactionId());
        assessment.setAccountId(event.accountId());
        assessment.setRuleScore(rules.score());
        assessment.setMlProbability(probability == null ? null : BigDecimal.valueOf(probability).setScale(4, RoundingMode.HALF_UP));
        assessment.setMlModelVersion(modelVersion);
        assessment.setMlAvailable(result.mlUsed());
        assessment.setFinalScore(result.finalScore());
        assessment.setRiskCategory(result.category());
        assessment.setDecision(result.decision());
        assessment.setExplanation(explanation);
        assessment.setDetectedAt(Instant.now());
        assessment.setMlFeatures(features.toMap());

        Map<String, FraudRuleEntity> rulesByCode = new HashMap<>();
        ruleEntities.forEach(r -> rulesByCode.put(r.getCode(), r));
        for (RuleMatch match : rules.matches()) {
            AssessmentRuleMatch row = new AssessmentRuleMatch();
            row.setAssessment(assessment);
            row.setRuleId(rulesByCode.get(match.ruleCode()).getId());
            row.setRuleCode(match.ruleCode());
            row.setPointsAdded(match.points());
            row.setDetail(match.detail().substring(0, Math.min(match.detail().length(), 255)));
            assessment.getRuleMatches().add(row);
        }
        assessmentRepository.save(assessment);

        // 7. Alert for risky transactions
        FraudAlert alert = null;
        if (result.category().isAtLeast(alertMinCategory)) {
            alert = new FraudAlert();
            alert.setAssessment(assessment);
            alert.setSeverity(result.category().name());
            alert.setStatus(AlertStatus.OPEN);
            alertRepository.save(alert);
        }

        // 8. Announce (sent after commit)
        publishDecision(assessment);
        if (alert != null) {
            publishAlert(assessment, alert);
        }
        log.info("Assessed {}: rule={} ml={} final={} {} -> {}", event.transactionId(), rules.score(),
                probability, result.finalScore(), result.category(), result.decision());
    }

    private void publishDecision(FraudAssessment a) {
        FraudDecisionEvent payload = new FraudDecisionEvent(a.getTransactionId(), a.getFinalScore(),
                a.getRiskCategory().name(), a.getDecision().name(), a.isMlAvailable(), a.getExplanation());
        eventPublisher.publishEvent(new OutboundEvent(Topics.FRAUD_DECISION, a.getTransactionId(),
                EventEnvelope.of("FraudDecision", payload)));
    }

    private void publishAlert(FraudAssessment a, FraudAlert alert) {
        String summary = a.getExplanation().substring(0, Math.min(a.getExplanation().length(), 300));
        FraudAlertEvent payload = new FraudAlertEvent(alert.getId(), a.getTransactionId(), a.getAccountId(),
                alert.getSeverity(), a.getFinalScore(), a.getRiskCategory().name(), a.getDecision().name(), summary);
        eventPublisher.publishEvent(new OutboundEvent(Topics.FRAUD_ALERT, a.getTransactionId(),
                EventEnvelope.of("FraudAlertRaised", payload)));
    }

    private static AccountActivity toActivity(TransactionCreatedEvent e, Instant occurredAt) {
        AccountActivity a = new AccountActivity();
        a.setTransactionId(e.transactionId());
        a.setAccountId(e.accountId());
        a.setAmount(e.amount());
        a.setCountry(e.country());
        a.setCity(e.city());
        a.setDeviceId(e.deviceId());
        a.setPaymentStatus(e.paymentStatus());
        a.setOccurredAt(occurredAt);
        return a;
    }
}
