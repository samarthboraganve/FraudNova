package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiskDecisionPolicyTest {

    private final RiskDecisionPolicy policy = new RiskDecisionPolicy();
    private final RiskPolicy defaults = RiskPolicy.defaults(); // 0.6 rule / 0.4 ml; 30 / 60 / 80

    @Test
    void blendsRuleScoreAndMlProbability() {
        PolicyResult r = policy.decide(50, 0.90, defaults); // 0.6*50 + 0.4*90 = 66
        assertEquals(66, r.finalScore());
        assertEquals(RiskCategory.HIGH, r.category());
        assertEquals(Decision.REVIEW, r.decision());
        assertTrue(r.mlUsed());
    }

    @Test
    void fallsBackToRuleScoreWhenMlIsUnavailable() {
        PolicyResult r = policy.decide(45, null, defaults);
        assertEquals(45, r.finalScore());
        assertEquals(RiskCategory.MEDIUM, r.category());
        assertFalse(r.mlUsed());
    }

    @Test
    void ignoresMlWhenDisabledByPolicy() {
        RiskPolicy noMl = new RiskPolicy(0.6, 0.4, 30, 60, 80, RiskCategory.MEDIUM, RiskCategory.CRITICAL, false, 2000);
        PolicyResult r = policy.decide(45, 0.99, noMl);
        assertEquals(45, r.finalScore());
        assertFalse(r.mlUsed());
    }

    @Test
    void lowMlProbabilityCannotDiluteAStrongRuleSignal() {
        PolicyResult r = policy.decide(90, 0.01, defaults); // blended would be 54, floor keeps it at 90
        assertEquals(90, r.finalScore());
        assertEquals(RiskCategory.CRITICAL, r.category());
        assertEquals(Decision.BLOCK, r.decision());
    }

    @Test
    void highMlProbabilityAloneDoesNotBlock() {
        PolicyResult r = policy.decide(0, 1.0, defaults); // 0.4*100 = 40
        assertEquals(40, r.finalScore());
        assertEquals(RiskCategory.MEDIUM, r.category());
        assertEquals(Decision.REVIEW, r.decision());
    }

    @Test
    void categoryBoundariesAreInclusive() {
        assertEquals(RiskCategory.LOW, policy.decide(29, null, defaults).category());
        assertEquals(RiskCategory.MEDIUM, policy.decide(30, null, defaults).category());
        assertEquals(RiskCategory.MEDIUM, policy.decide(59, null, defaults).category());
        assertEquals(RiskCategory.HIGH, policy.decide(60, null, defaults).category());
        assertEquals(RiskCategory.HIGH, policy.decide(79, null, defaults).category());
        assertEquals(RiskCategory.CRITICAL, policy.decide(80, null, defaults).category());
        assertEquals(Decision.ALLOW, policy.decide(0, null, defaults).decision());
    }

    @Test
    void thresholdsAreConfigurable() {
        RiskPolicy strict = new RiskPolicy(0.6, 0.4, 10, 20, 30, RiskCategory.MEDIUM, RiskCategory.HIGH, true, 2000);
        PolicyResult r = policy.decide(25, null, strict);
        assertEquals(RiskCategory.HIGH, r.category());
        assertEquals(Decision.BLOCK, r.decision());
    }

    @Test
    void finalScoreIsAlwaysWithin0And100() {
        assertEquals(100, policy.decide(100, 1.0, defaults).finalScore());
        assertEquals(0, policy.decide(0, 0.0, defaults).finalScore());
    }
}
