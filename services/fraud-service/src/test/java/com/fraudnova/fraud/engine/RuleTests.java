package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleMatch;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.fraudnova.fraud.engine.RuleTestSupport.cfg;
import static com.fraudnova.fraud.engine.RuleTestSupport.past;
import static com.fraudnova.fraud.engine.RuleTestSupport.tx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleTests {

    // ---------- HIGH_AMOUNT ----------
    private final HighAmountRule highAmount = new HighAmountRule();
    private final Map<String, Object> highAmountParams = Map.of("amountThreshold", 50000, "avgMultiplier", 5.0, "lookbackDays", 30);

    @Test
    @DisplayName("HIGH_AMOUNT fires at or above the absolute limit")
    void highAmountAboveLimit() {
        Optional<RuleMatch> m = highAmount.evaluate(tx("50000.00", "IN", "SUCCESS"), List.of(), cfg("HIGH_AMOUNT", 25, highAmountParams));
        assertTrue(m.isPresent());
        assertEquals(25, m.get().points());
    }

    @Test
    @DisplayName("HIGH_AMOUNT does not fire for a normal amount with no history")
    void highAmountNormal() {
        assertTrue(highAmount.evaluate(tx("1200.00", "IN", "SUCCESS"), List.of(), cfg("HIGH_AMOUNT", 25, highAmountParams)).isEmpty());
    }

    @Test
    @DisplayName("HIGH_AMOUNT fires when the amount is far above the account's average")
    void highAmountAboveAverage() {
        List<ActivityRecord> history = List.of(
                past("500.00", "IN", "SUCCESS", Duration.ofDays(1)),
                past("600.00", "IN", "SUCCESS", Duration.ofDays(2)),
                past("400.00", "IN", "SUCCESS", Duration.ofDays(3)));
        // average 500 -> 5x = 2500; 3000 is above it but below the absolute limit
        assertTrue(highAmount.evaluate(tx("3000.00", "IN", "SUCCESS"), history, cfg("HIGH_AMOUNT", 25, highAmountParams)).isPresent());
        assertTrue(highAmount.evaluate(tx("2000.00", "IN", "SUCCESS"), history, cfg("HIGH_AMOUNT", 25, highAmountParams)).isEmpty());
    }

    @Test
    @DisplayName("HIGH_AMOUNT ignores the average when there is too little history")
    void highAmountNeedsHistory() {
        List<ActivityRecord> history = List.of(past("100.00", "IN", "SUCCESS", Duration.ofDays(1)));
        assertTrue(highAmount.evaluate(tx("5000.00", "IN", "SUCCESS"), history, cfg("HIGH_AMOUNT", 25, highAmountParams)).isEmpty());
    }

    // ---------- RAPID_TRANSACTIONS ----------
    private final RapidTransactionsRule rapid = new RapidTransactionsRule();
    private final Map<String, Object> rapidParams = Map.of("windowMinutes", 10, "maxCount", 5);

    private List<ActivityRecord> recentTransactions(int n) {
        List<ActivityRecord> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            list.add(past("100." + String.format("%02d", i), "IN", "SUCCESS", Duration.ofMinutes(i)));
        }
        return list;
    }

    @Test
    @DisplayName("RAPID_TRANSACTIONS fires when the limit is exceeded (history + current)")
    void rapidFires() {
        // 5 in history + current = 6 > 5
        assertTrue(rapid.evaluate(tx("10.00", "IN", "SUCCESS"), recentTransactions(5), cfg("RAPID_TRANSACTIONS", 20, rapidParams)).isPresent());
    }

    @Test
    @DisplayName("RAPID_TRANSACTIONS stays quiet at exactly the limit")
    void rapidAtLimit() {
        // 4 in history + current = 5, not > 5
        assertTrue(rapid.evaluate(tx("10.00", "IN", "SUCCESS"), recentTransactions(4), cfg("RAPID_TRANSACTIONS", 20, rapidParams)).isEmpty());
    }

    @Test
    @DisplayName("RAPID_TRANSACTIONS ignores transactions outside the window")
    void rapidOutsideWindow() {
        List<ActivityRecord> old = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            old.add(past("100.00", "IN", "SUCCESS", Duration.ofMinutes(30 + i)));
        }
        assertTrue(rapid.evaluate(tx("10.00", "IN", "SUCCESS"), old, cfg("RAPID_TRANSACTIONS", 20, rapidParams)).isEmpty());
    }

    // ---------- REPEATED_SAME_AMOUNT ----------
    private final RepeatedSameAmountRule repeated = new RepeatedSameAmountRule();
    private final Map<String, Object> repeatedParams = Map.of("windowMinutes", 60, "minRepeats", 3);

    @Test
    @DisplayName("REPEATED_SAME_AMOUNT fires when the same amount occurs minRepeats times")
    void repeatedFires() {
        List<ActivityRecord> history = List.of(
                past("499.00", "IN", "SUCCESS", Duration.ofMinutes(5)),
                past("499.00", "IN", "SUCCESS", Duration.ofMinutes(15)));
        assertTrue(repeated.evaluate(tx("499.00", "IN", "SUCCESS"), history, cfg("REPEATED_SAME_AMOUNT", 15, repeatedParams)).isPresent());
    }

    @Test
    @DisplayName("REPEATED_SAME_AMOUNT does not fire for different amounts")
    void repeatedDifferentAmounts() {
        List<ActivityRecord> history = List.of(
                past("499.00", "IN", "SUCCESS", Duration.ofMinutes(5)),
                past("500.00", "IN", "SUCCESS", Duration.ofMinutes(15)));
        assertTrue(repeated.evaluate(tx("499.00", "IN", "SUCCESS"), history, cfg("REPEATED_SAME_AMOUNT", 15, repeatedParams)).isEmpty());
    }

    // ---------- UNUSUAL_LOCATION ----------
    private final UnusualLocationRule location = new UnusualLocationRule();
    private final Map<String, Object> locationParams = Map.of("lookbackDays", 30);

    @Test
    @DisplayName("UNUSUAL_LOCATION fires for a country never seen in the history")
    void locationFires() {
        List<ActivityRecord> history = List.of(past("100.00", "IN", "SUCCESS", Duration.ofDays(2)));
        Optional<RuleMatch> m = location.evaluate(tx("100.00", "RU", "SUCCESS"), history, cfg("UNUSUAL_LOCATION", 20, locationParams));
        assertTrue(m.isPresent());
        assertTrue(m.get().detail().contains("RU"));
    }

    @Test
    @DisplayName("UNUSUAL_LOCATION does not fire for a known country, or with no history")
    void locationQuiet() {
        List<ActivityRecord> history = List.of(past("100.00", "IN", "SUCCESS", Duration.ofDays(2)));
        assertTrue(location.evaluate(tx("100.00", "in", "SUCCESS"), history, cfg("UNUSUAL_LOCATION", 20, locationParams)).isEmpty());
        assertTrue(location.evaluate(tx("100.00", "RU", "SUCCESS"), List.of(), cfg("UNUSUAL_LOCATION", 20, locationParams)).isEmpty());
    }

    // ---------- FAILED_ATTEMPTS ----------
    private final FailedAttemptsRule failed = new FailedAttemptsRule();
    private final Map<String, Object> failedParams = Map.of("windowMinutes", 60, "maxFailures", 3);

    @Test
    @DisplayName("FAILED_ATTEMPTS fires when failures exceed the limit (current counts)")
    void failedFires() {
        List<ActivityRecord> history = List.of(
                past("10.00", "IN", "FAILED", Duration.ofMinutes(5)),
                past("10.00", "IN", "FAILED", Duration.ofMinutes(10)),
                past("10.00", "IN", "FAILED", Duration.ofMinutes(15)));
        assertTrue(failed.evaluate(tx("10.00", "IN", "FAILED"), history, cfg("FAILED_ATTEMPTS", 25, failedParams)).isPresent());
    }

    @Test
    @DisplayName("FAILED_ATTEMPTS ignores successful payments and stays quiet at the limit")
    void failedQuiet() {
        List<ActivityRecord> history = List.of(
                past("10.00", "IN", "FAILED", Duration.ofMinutes(5)),
                past("10.00", "IN", "FAILED", Duration.ofMinutes(10)),
                past("10.00", "IN", "SUCCESS", Duration.ofMinutes(15)));
        assertTrue(failed.evaluate(tx("10.00", "IN", "FAILED"), history, cfg("FAILED_ATTEMPTS", 25, failedParams)).isEmpty());
    }

    // ---------- HIGH_FREQUENCY ----------
    private final HighFrequencyRule frequency = new HighFrequencyRule();

    @Test
    @DisplayName("HIGH_FREQUENCY fires when the daily count exceeds the limit")
    void frequencyFires() {
        List<ActivityRecord> history = new ArrayList<>();
        for (int i = 1; i <= 20; i++) {
            history.add(past("50.00", "IN", "SUCCESS", Duration.ofMinutes(i * 30L)));
        }
        assertTrue(frequency.evaluate(tx("50.00", "IN", "SUCCESS"), history,
                cfg("HIGH_FREQUENCY", 15, Map.of("windowHours", 24, "maxCount", 20))).isPresent());
        assertFalse(frequency.evaluate(tx("50.00", "IN", "SUCCESS"), history.subList(0, 10),
                cfg("HIGH_FREQUENCY", 15, Map.of("windowHours", 24, "maxCount", 20))).isPresent());
    }
}
