package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleEvaluation;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Runs every enabled rule and adds up the points of the rules that fired (clamped to 100).
 * Which rules run, and their weights and thresholds, come from RuleConfig objects, so admins
 * can change behaviour without a deployment.
 */
public class RuleEngine {

    private final Map<String, FraudRule> rulesByCode = new HashMap<>();

    public RuleEngine(List<FraudRule> rules) {
        for (FraudRule rule : rules) {
            rulesByCode.put(rule.code(), rule);
        }
    }

    public boolean supports(String code) {
        return rulesByCode.containsKey(code);
    }

    public RuleEvaluation evaluate(TransactionFacts tx, List<ActivityRecord> history, List<RuleConfig> configs) {
        List<RuleMatch> matches = new ArrayList<>();
        for (RuleConfig cfg : configs) {
            if (!cfg.enabled()) {
                continue;
            }
            FraudRule rule = rulesByCode.get(cfg.code());
            if (rule == null) {
                continue; // configured in the DB but no implementation: ignore instead of failing the whole analysis
            }
            rule.evaluate(tx, history, cfg).ifPresent(matches::add);
        }
        matches.sort((a, b) -> Integer.compare(b.points(), a.points()));
        int score = Math.min(100, matches.stream().mapToInt(RuleMatch::points).sum());
        return new RuleEvaluation(score, List.copyOf(matches));
    }
}
