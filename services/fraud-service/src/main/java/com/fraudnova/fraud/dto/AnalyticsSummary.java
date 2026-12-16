package com.fraudnova.fraud.dto;

import java.util.List;
import java.util.Map;

public record AnalyticsSummary(
        long totalAssessments,
        Map<String, Long> byCategory,
        Map<String, Long> byDecision,
        long openAlerts,
        long highRiskCount,
        double averageFinalScore,
        List<DailyCount> last7Days,
        List<RuleHit> topRules) {

    public record DailyCount(String date, long total, long highRisk) {
    }

    public record RuleHit(String ruleCode, long hits) {
    }
}
