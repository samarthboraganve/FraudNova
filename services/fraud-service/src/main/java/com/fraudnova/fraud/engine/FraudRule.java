package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.util.List;
import java.util.Optional;

/**
 * One fraud rule (Strategy pattern). A rule is a pure function: same inputs, same output,
 * no database or network access. That is what makes every rule trivially unit-testable.
 */
public interface FraudRule {

    /** Stable key; matches fraud_rules.code in the database. */
    String code();

    /** @return a match (carrying the configured weight as points) or empty when the rule does not fire. */
    Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig config);
}
