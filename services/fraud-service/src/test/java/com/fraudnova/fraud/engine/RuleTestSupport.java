package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/** Small builders so each test reads like a sentence. */
final class RuleTestSupport {

    static final Instant NOW = Instant.parse("2026-11-20T10:00:00Z");

    private RuleTestSupport() {
    }

    static TransactionFacts tx(String amount, String country, String status) {
        return new TransactionFacts("TXN-CURRENT", "ACC-1", new BigDecimal(amount), country, "Bengaluru",
                "dev-1", status, "GROCERY", NOW);
    }

    static ActivityRecord past(String amount, String country, String status, Duration ago) {
        return new ActivityRecord("TXN-" + Math.abs((amount + country + status + ago).hashCode()),
                new BigDecimal(amount), country, "Bengaluru", "dev-1", status, NOW.minus(ago));
    }

    static RuleConfig cfg(String code, int weight, Map<String, Object> params) {
        return new RuleConfig(code, weight, params, true);
    }
}
