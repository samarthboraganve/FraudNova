package com.fraudnova.fraud.engine;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.RuleConfig;
import com.fraudnova.fraud.domain.RuleEvaluation;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static com.fraudnova.fraud.engine.RuleTestSupport.past;
import static com.fraudnova.fraud.engine.RuleTestSupport.tx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RuleEngineTest {

    private final RuleEngine engine = new RuleEngine(List.of(
            new HighAmountRule(), new RapidTransactionsRule(), new RepeatedSameAmountRule(),
            new UnusualLocationRule(), new FailedAttemptsRule(), new HighFrequencyRule()));

    private List<RuleConfig> defaultConfigs() {
        return List.of(
                new RuleConfig("HIGH_AMOUNT", 25, Map.of("amountThreshold", 50000), true),
                new RuleConfig("UNUSUAL_LOCATION", 20, Map.of("lookbackDays", 30), true),
                new RuleConfig("FAILED_ATTEMPTS", 25, Map.of("windowMinutes", 60, "maxFailures", 3), true));
    }

    @Test
    void cleanTransactionScoresZero() {
        RuleEvaluation e = engine.evaluate(tx("500.00", "IN", "SUCCESS"), List.of(), defaultConfigs());
        assertEquals(0, e.score());
        assertTrue(e.matches().isEmpty());
    }

    @Test
    void scoreIsSumOfMatchedWeights() {
        List<ActivityRecord> history = List.of(past("100.00", "IN", "SUCCESS", Duration.ofDays(1)));
        RuleEvaluation e = engine.evaluate(tx("90000.00", "RU", "SUCCESS"), history, defaultConfigs());
        assertEquals(45, e.score()); // HIGH_AMOUNT 25 + UNUSUAL_LOCATION 20
        assertEquals(2, e.matches().size());
        assertEquals("HIGH_AMOUNT", e.matches().get(0).ruleCode()); // highest points first
    }

    @Test
    void disabledRulesAreSkipped() {
        List<RuleConfig> configs = List.of(new RuleConfig("HIGH_AMOUNT", 25, Map.of("amountThreshold", 50000), false));
        assertEquals(0, engine.evaluate(tx("90000.00", "IN", "SUCCESS"), List.of(), configs).score());
    }

    @Test
    void unknownRuleCodeIsIgnored() {
        List<RuleConfig> configs = List.of(new RuleConfig("DOES_NOT_EXIST", 50, Map.of(), true));
        assertEquals(0, engine.evaluate(tx("10.00", "IN", "SUCCESS"), List.of(), configs).score());
    }

    @Test
    void scoreIsClampedTo100() {
        List<RuleConfig> configs = List.of(
                new RuleConfig("HIGH_AMOUNT", 70, Map.of("amountThreshold", 1000), true),
                new RuleConfig("FAILED_ATTEMPTS", 70, Map.of("windowMinutes", 60, "maxFailures", 0), true));
        assertEquals(100, engine.evaluate(tx("5000.00", "IN", "FAILED"), List.of(), configs).score());
    }

    @Test
    void ruleChangesTakeEffectWithoutCodeChanges() {
        List<RuleConfig> strict = List.of(new RuleConfig("HIGH_AMOUNT", 25, Map.of("amountThreshold", 1000), true));
        List<RuleConfig> lenient = List.of(new RuleConfig("HIGH_AMOUNT", 25, Map.of("amountThreshold", 100000), true));
        assertEquals(25, engine.evaluate(tx("5000.00", "IN", "SUCCESS"), List.of(), strict).score());
        assertEquals(0, engine.evaluate(tx("5000.00", "IN", "SUCCESS"), List.of(), lenient).score());
    }
}
