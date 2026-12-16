package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.RiskCategory;

import java.util.LinkedHashMap;
import java.util.Map;

/** The configurable decision policy (stored as key/value rows in risk_policy_settings). */
public record RiskPolicy(
        double weightRule,
        double weightMl,
        int mediumThreshold,
        int highThreshold,
        int criticalThreshold,
        RiskCategory reviewMinCategory,
        RiskCategory blockMinCategory,
        boolean mlEnabled,
        int mlTimeoutMs) {

    public static RiskPolicy defaults() {
        return new RiskPolicy(0.60, 0.40, 30, 60, 80, RiskCategory.MEDIUM, RiskCategory.CRITICAL, true, 2000);
    }

    /** Missing keys fall back to defaults; malformed values raise IllegalArgumentException naming the key. */
    public static RiskPolicy fromSettings(Map<String, String> s) {
        RiskPolicy d = defaults();
        RiskPolicy p = new RiskPolicy(
                dbl(s, "weight.rule", d.weightRule),
                dbl(s, "weight.ml", d.weightMl),
                integer(s, "threshold.medium", d.mediumThreshold),
                integer(s, "threshold.high", d.highThreshold),
                integer(s, "threshold.critical", d.criticalThreshold),
                category(s, "decision.review.min_category", d.reviewMinCategory),
                category(s, "decision.block.min_category", d.blockMinCategory),
                bool(s, "ml.enabled", d.mlEnabled),
                integer(s, "ml.timeout_ms", d.mlTimeoutMs));
        p.validate();
        return p;
    }

    public Map<String, String> toSettings() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("weight.rule", String.valueOf(weightRule));
        m.put("weight.ml", String.valueOf(weightMl));
        m.put("threshold.medium", String.valueOf(mediumThreshold));
        m.put("threshold.high", String.valueOf(highThreshold));
        m.put("threshold.critical", String.valueOf(criticalThreshold));
        m.put("decision.review.min_category", reviewMinCategory.name());
        m.put("decision.block.min_category", blockMinCategory.name());
        m.put("ml.enabled", String.valueOf(mlEnabled));
        m.put("ml.timeout_ms", String.valueOf(mlTimeoutMs));
        return m;
    }

    public void validate() {
        if (weightRule < 0 || weightMl < 0 || weightRule + weightMl <= 0) {
            throw new IllegalArgumentException("Weights must be non-negative and must not both be zero");
        }
        if (!(mediumThreshold > 0 && mediumThreshold < highThreshold && highThreshold < criticalThreshold && criticalThreshold <= 100)) {
            throw new IllegalArgumentException("Thresholds must satisfy 0 < medium < high < critical <= 100");
        }
        if (reviewMinCategory == RiskCategory.LOW || blockMinCategory == RiskCategory.LOW) {
            throw new IllegalArgumentException("Review and block categories must be MEDIUM or higher");
        }
        if (blockMinCategory.ordinal() < reviewMinCategory.ordinal()) {
            throw new IllegalArgumentException("Block category must not be lower than the review category");
        }
        if (mlTimeoutMs < 100 || mlTimeoutMs > 30000) {
            throw new IllegalArgumentException("ML timeout must be between 100 and 30000 ms");
        }
    }

    public RiskCategory categoryFor(int score) {
        if (score >= criticalThreshold) return RiskCategory.CRITICAL;
        if (score >= highThreshold) return RiskCategory.HIGH;
        if (score >= mediumThreshold) return RiskCategory.MEDIUM;
        return RiskCategory.LOW;
    }

    private static double dbl(Map<String, String> s, String key, double def) {
        String v = s.get(key);
        if (v == null) return def;
        try {
            return Double.parseDouble(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for setting '" + key + "': " + v);
        }
    }

    private static int integer(Map<String, String> s, String key, int def) {
        String v = s.get(key);
        if (v == null) return def;
        try {
            return Integer.parseInt(v.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for setting '" + key + "': " + v);
        }
    }

    private static boolean bool(Map<String, String> s, String key, boolean def) {
        String v = s.get(key);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static RiskCategory category(Map<String, String> s, String key, RiskCategory def) {
        String v = s.get(key);
        if (v == null) return def;
        try {
            return RiskCategory.valueOf(v.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid category for setting '" + key + "': " + v);
        }
    }
}
