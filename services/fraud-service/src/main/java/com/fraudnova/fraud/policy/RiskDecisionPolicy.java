package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;

/**
 * Combines the rule score and the (optional) ML probability into a final score, category and decision.
 * ML is one signal, never the sole decision-maker:
 *  - blended = (wRule * ruleScore + wMl * mlProbability * 100) / (wRule + wMl)
 *  - without an ML result (service down or disabled) the rule score is used alone
 *  - a very strong rule signal (>= critical threshold) cannot be diluted by a low ML probability
 */
public class RiskDecisionPolicy {

    public PolicyResult decide(int ruleScore, Double mlProbability, RiskPolicy policy) {
        boolean mlUsed = policy.mlEnabled() && mlProbability != null;

        double blended;
        if (mlUsed) {
            double totalWeight = policy.weightRule() + policy.weightMl();
            blended = (policy.weightRule() * ruleScore + policy.weightMl() * mlProbability * 100.0) / totalWeight;
        } else {
            blended = ruleScore;
        }

        int finalScore = (int) Math.round(blended);
        if (ruleScore >= policy.criticalThreshold()) {
            finalScore = Math.max(finalScore, ruleScore);
        }
        finalScore = Math.max(0, Math.min(100, finalScore));

        RiskCategory category = policy.categoryFor(finalScore);
        Decision decision;
        if (category.isAtLeast(policy.blockMinCategory())) {
            decision = Decision.BLOCK;
        } else if (category.isAtLeast(policy.reviewMinCategory())) {
            decision = Decision.REVIEW;
        } else {
            decision = Decision.ALLOW;
        }
        return new PolicyResult(finalScore, category, decision, mlUsed);
    }
}
