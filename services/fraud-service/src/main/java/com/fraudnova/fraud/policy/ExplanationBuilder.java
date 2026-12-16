package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.RuleEvaluation;
import com.fraudnova.fraud.domain.RuleMatch;

import java.util.Locale;
import java.util.stream.Collectors;

/** Builds the human-readable explanation stored with every assessment. */
public final class ExplanationBuilder {

    private ExplanationBuilder() {
    }

    public static String build(RuleEvaluation rules, Double mlProbability, String modelVersion,
                               boolean mlEnabledByPolicy, PolicyResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("Rule score ").append(rules.score()).append("/100");
        if (rules.matches().isEmpty()) {
            sb.append(" (no rules matched). ");
        } else {
            String detail = rules.matches().stream()
                    .map((RuleMatch m) -> m.ruleCode() + " +" + m.points() + ": " + m.detail())
                    .collect(Collectors.joining("; "));
            sb.append(" from ").append(detail).append(". ");
        }
        if (result.mlUsed()) {
            sb.append(String.format(Locale.ROOT, "ML fraud probability %.4f (model %s). ", mlProbability, modelVersion));
        } else if (!mlEnabledByPolicy) {
            sb.append("ML disabled by policy; rule score used alone. ");
        } else {
            sb.append("ML service unavailable; rule score used alone. ");
        }
        sb.append("Final score ").append(result.finalScore())
                .append(" -> ").append(result.category())
                .append(" -> ").append(result.decision()).append(".");
        return sb.toString();
    }
}
