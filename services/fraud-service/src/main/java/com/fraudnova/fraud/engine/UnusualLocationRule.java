package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/**
 * Country differs from every country in the account's recent history.
 * Needs history: with none, there is nothing to compare against, so the rule does not fire.
 * Params: lookbackDays (30).
 */
public class UnusualLocationRule implements FraudRule {

    public static final String CODE = "UNUSUAL_LOCATION";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        int lookbackDays = cfg.intParam("lookbackDays", 30);
        List<ActivityRecord> recent = HistoryWindow.within(history, tx.occurredAt(), Duration.ofDays(lookbackDays));
        if (recent.isEmpty()) {
            return Optional.empty();
        }
        boolean seenBefore = recent.stream().anyMatch(r -> r.country().equalsIgnoreCase(tx.country()));
        if (!seenBefore) {
            TreeSet<String> seen = new TreeSet<>();
            recent.forEach(r -> seen.add(r.country().toUpperCase()));
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    "Country " + tx.country() + " not seen in the last " + lookbackDays + " days (usual: " + String.join(", ", seen) + ")"));
        }
        return Optional.empty();
    }
}
