package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** More failed payments than allowed inside a window. Params: windowMinutes (60), maxFailures (3). */
public class FailedAttemptsRule implements FraudRule {

    public static final String CODE = "FAILED_ATTEMPTS";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        int windowMinutes = cfg.intParam("windowMinutes", 60);
        int maxFailures = cfg.intParam("maxFailures", 3);
        long failures = HistoryWindow.within(history, tx.occurredAt(), Duration.ofMinutes(windowMinutes)).stream()
                .filter(ActivityRecord::failed)
                .count() + (tx.failed() ? 1L : 0L);
        if (failures > maxFailures) {
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    failures + " failed payment attempts within " + windowMinutes + " minutes (limit " + maxFailures + ")"));
        }
        return Optional.empty();
    }
}
