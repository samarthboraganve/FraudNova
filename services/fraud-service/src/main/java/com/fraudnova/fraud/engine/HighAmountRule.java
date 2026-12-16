package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleMatch;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Fires when the amount is above an absolute limit, or many times higher than the account's
 * recent average (only when there is enough history to compute a meaningful average).
 * Params: amountThreshold (50000), avgMultiplier (5.0), lookbackDays (30), minHistory (3).
 */
public class HighAmountRule implements FraudRule {

    public static final String CODE = "HIGH_AMOUNT";

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Optional<RuleMatch> evaluate(TransactionFacts tx, List<ActivityRecord> history, RuleConfig cfg) {
        BigDecimal threshold = BigDecimal.valueOf(cfg.doubleParam("amountThreshold", 50000));
        double multiplier = cfg.doubleParam("avgMultiplier", 5.0);
        int lookbackDays = cfg.intParam("lookbackDays", 30);
        int minHistory = cfg.intParam("minHistory", 3);

        if (tx.amount().compareTo(threshold) >= 0) {
            return Optional.of(new RuleMatch(CODE, cfg.weight(),
                    "Amount " + tx.amount().toPlainString() + " is at or above the limit of " + threshold.toPlainString()));
        }

        List<ActivityRecord> recent = HistoryWindow.within(history, tx.occurredAt(), Duration.ofDays(lookbackDays));
        if (recent.size() >= minHistory) {
            BigDecimal sum = recent.stream().map(ActivityRecord::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal avg = sum.divide(BigDecimal.valueOf(recent.size()), 2, RoundingMode.HALF_UP);
            if (avg.signum() > 0 && tx.amount().compareTo(avg.multiply(BigDecimal.valueOf(multiplier))) > 0) {
                return Optional.of(new RuleMatch(CODE, cfg.weight(),
                        "Amount " + tx.amount().toPlainString() + " is more than " + multiplier
                                + "x the recent average of " + avg.toPlainString()));
            }
        }
        return Optional.empty();
    }
}
