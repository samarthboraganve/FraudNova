package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.domain.RuleEvaluation;
import com.fraudnova.fraud.domain.RuleMatch;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ExplanationBuilderTest {

    private final RuleEvaluation withMatch = new RuleEvaluation(25, List.of(new RuleMatch("HIGH_AMOUNT", 25, "Amount too high")));

    @Test
    void explainsRulesMlAndOutcome() {
        PolicyResult r = new PolicyResult(61, RiskCategory.HIGH, Decision.REVIEW, true);
        String text = ExplanationBuilder.build(withMatch, 0.9123, "v1.0.0", true, r);
        assertTrue(text.contains("HIGH_AMOUNT +25: Amount too high"));
        assertTrue(text.contains("0.9123"));
        assertTrue(text.contains("v1.0.0"));
        assertTrue(text.contains("HIGH") && text.contains("REVIEW"));
    }

    @Test
    void sayssoWhenMlWasUnavailable() {
        PolicyResult r = new PolicyResult(25, RiskCategory.LOW, Decision.ALLOW, false);
        assertTrue(ExplanationBuilder.build(withMatch, null, null, true, r).contains("ML service unavailable"));
    }

    @Test
    void saysSoWhenMlIsDisabledAndNoRuleMatched() {
        PolicyResult r = new PolicyResult(0, RiskCategory.LOW, Decision.ALLOW, false);
        String text = ExplanationBuilder.build(new RuleEvaluation(0, List.of()), null, null, false, r);
        assertTrue(text.contains("no rules matched"));
        assertTrue(text.contains("ML disabled by policy"));
    }
}
