package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** Too many transactions from one account in a short window. Params: windowMinutes (10), maxCount (5). */
public class RapidTransactionsRule implements FraudRule {

    public static final String CODE = "RAPID_TRANSACTIONS";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        int windowMinutes = cfg.intParam("windowMinutes", 10);
        int maxCount = cfg.intParam("maxCount", 5);
        long count = HistoryWindow.within(history, tx.occurredAt(), Duration.ofMinutes(windowMinutes)).size() + 1L; // +1 = this one
        if (count > maxCount) {
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    count + " transactions within " + windowMinutes + " minutes (limit " + maxCount + ")"));
        }
        return Optional.empty();
    }
}
