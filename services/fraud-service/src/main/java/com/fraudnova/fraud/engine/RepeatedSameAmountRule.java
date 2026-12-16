package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** The same amount repeated again and again (card testing / scripted payments). Params: windowMinutes (60), minRepeats (3). */
public class RepeatedSameAmountRule implements FraudRule {

    public static final String CODE = "REPEATED_SAME_AMOUNT";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        int windowMinutes = cfg.intParam("windowMinutes", 60);
        int minRepeats = cfg.intParam("minRepeats", 3);
        long same = HistoryWindow.within(history, tx.occurredAt(), Duration.ofMinutes(windowMinutes)).stream()
                .filter(r -> r.amount().compareTo(tx.amount()) == 0)
                .count() + 1L; // +1 = this one
        if (same >= minRepeats) {
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    "Amount " + tx.amount().toPlainString() + " repeated " + same + " times within " + windowMinutes + " minutes"));
        }
        return Optional.empty();
    }
}
