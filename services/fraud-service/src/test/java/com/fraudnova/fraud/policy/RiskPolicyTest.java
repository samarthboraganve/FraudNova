package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.RiskCategory;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskPolicyTest {

    @Test
    void defaultsAreValid() {
        RiskPolicy.defaults().validate();
    }

    @Test
    void parsesSettingsFromDatabaseStrings() {
        RiskPolicy p = RiskPolicy.fromSettings(Map.of(
                "weight.rule", "0.70", "weight.ml", "0.30", "threshold.medium", "25", "threshold.high", "55",
                "threshold.critical", "85", "decision.review.min_category", "high",
                "decision.block.min_category", "CRITICAL", "ml.enabled", "false", "ml.timeout_ms", "1500"));
        assertEquals(0.70, p.weightRule());
        assertEquals(85, p.criticalThreshold());
        assertEquals(RiskCategory.HIGH, p.reviewMinCategory());
        assertEquals(1500, p.mlTimeoutMs());
        assertTrue(!p.mlEnabled());
    }

    @Test
    void missingSettingsFallBackToDefaults() {
        assertEquals(RiskPolicy.defaults(), RiskPolicy.fromSettings(Map.of()));
    }

    @Test
    void rejectsMalformedValues() {
        assertThrows(IllegalArgumentException.class, () -> RiskPolicy.fromSettings(Map.of("threshold.high", "abc")));
        assertThrows(IllegalArgumentException.class, () -> RiskPolicy.fromSettings(Map.of("decision.block.min_category", "SEVERE")));
    }

    @Test
    void rejectsInvalidThresholdOrdering() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskPolicy.fromSettings(Map.of("threshold.medium", "70", "threshold.high", "60")));
        assertThrows(IllegalArgumentException.class,
                () -> RiskPolicy.fromSettings(Map.of("threshold.critical", "101")));
    }

    @Test
    void rejectsInvalidWeightsAndCategories() {
        assertThrows(IllegalArgumentException.class,
                () -> RiskPolicy.fromSettings(Map.of("weight.rule", "0", "weight.ml", "0")));
        assertThrows(IllegalArgumentException.class,
                () -> RiskPolicy.fromSettings(Map.of("decision.review.min_category", "LOW")));
        assertThrows(IllegalArgumentException.class,
                () -> RiskPolicy.fromSettings(Map.of("decision.review.min_category", "CRITICAL", "decision.block.min_category", "HIGH")));
    }

    @Test
    void roundTripsThroughSettingsMap() {
        RiskPolicy original = RiskPolicy.defaults();
        assertEquals(original, RiskPolicy.fromSettings(original.toSettings()));
    }
}
