package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** Daily volume far above normal. Params: windowHours (24), maxCount (20). */
public class HighFrequencyRule implements FraudRule {

    public static final String CODE = "HIGH_FREQUENCY";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        int windowHours = cfg.intParam("windowHours", 24);
        int maxCount = cfg.intParam("maxCount", 20);
        long count = HistoryWindow.within(history, tx.occurredAt(), Duration.ofHours(windowHours)).size() + 1L;
        if (count > maxCount) {
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    count + " transactions within " + windowHours + " hours (limit " + maxCount + ")"));
        }
        return Optional.empty();
    }
}
