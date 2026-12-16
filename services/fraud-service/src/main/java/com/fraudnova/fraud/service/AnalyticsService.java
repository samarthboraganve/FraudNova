package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.dto.AnalyticsSummary;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.repository.AssessmentRuleMatchRepository;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AnalyticsService {

    private final FraudAssessmentRepository assessmentRepository;
    private final FraudAlertRepository alertRepository;
    private final AssessmentRuleMatchRepository matchRepository;

    public AnalyticsService(FraudAssessmentRepository assessmentRepository, FraudAlertRepository alertRepository,
                            AssessmentRuleMatchRepository matchRepository) {
        this.assessmentRepository = assessmentRepository;
        this.alertRepository = alertRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsSummary summary() {
        Map<String, Long> byCategory = new LinkedHashMap<>();
        for (RiskCategory c : RiskCategory.values()) {
            byCategory.put(c.name(), assessmentRepository.countByRiskCategory(c));
        }
        Map<String, Long> byDecision = new LinkedHashMap<>();
        for (Decision d : Decision.values()) {
            byDecision.put(d.name(), assessmentRepository.countByDecision(d));
        }
        long total = byCategory.values().stream().mapToLong(Long::longValue).sum();
        long highRisk = byCategory.get("HIGH") + byCategory.get("CRITICAL");
        Double avg = assessmentRepository.averageFinalScore();

        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        List<AnalyticsSummary.DailyCount> daily = assessmentRepository.dailyCounts(since).stream()
                .map(row -> new AnalyticsSummary.DailyCount(String.valueOf(row[0]),
                        ((Number) row[1]).longValue(), ((Number) row[2]).longValue()))
                .toList();
        List<AnalyticsSummary.RuleHit> topRules = matchRepository.ruleHitCounts().stream()
                .map(row -> new AnalyticsSummary.RuleHit(String.valueOf(row[0]), ((Number) row[1]).longValue()))
                .toList();

        return new AnalyticsSummary(total, byCategory, byDecision, alertRepository.countByStatus(AlertStatus.OPEN), highRisk,
                avg == null ? 0.0 : BigDecimal.valueOf(avg).setScale(2, RoundingMode.HALF_UP).doubleValue(), daily, topRules);
    }
}
