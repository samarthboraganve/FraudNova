package com.fraudnova.fraud.ml;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.TransactionFacts;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeatureExtractorTest {

    private static final Instant NOW = Instant.parse("2026-11-20T03:30:00Z"); // a Friday, 03:30 UTC

    private TransactionFacts tx(String amount, String country, String device, String status) {
        return new TransactionFacts("TXN-X", "ACC-1", new BigDecimal(amount), country, "City", device, status, "ELECTRONICS", NOW);
    }

    private ActivityRecord past(String amount, String country, String device, String status, Duration ago) {
        return new ActivityRecord("TXN-" + ago.toMinutes(), new BigDecimal(amount), country, "City", device, status, NOW.minus(ago));
    }

    @Test
    void firstEverTransactionHasNeutralFeatures() {
        MlFeatures f = FeatureExtractor.extract(tx("1000.00", "IN", "dev-1", "SUCCESS"), List.of());
        assertEquals(1000.0, f.amount());
        assertEquals(1.0, f.amountToAvgRatio());
        assertEquals(1, f.txnCount10m());
        assertEquals(1, f.txnCount24h());
        assertEquals(0, f.failedAttempts1h());
        assertTrue(f.newDevice());
        assertFalse(f.countryMismatch());
    }

    @Test
    void timeFeaturesUseUtc() {
        MlFeatures f = FeatureExtractor.extract(tx("10.00", "IN", "dev-1", "SUCCESS"), List.of());
        assertEquals(3, f.hourOfDay());
        assertEquals(5, f.dayOfWeek()); // Friday
        assertEquals("ELECTRONICS", f.merchantCategory());
    }

    @Test
    void countsIncludeTheCurrentTransactionAndRespectWindows() {
        List<ActivityRecord> history = List.of(
                past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofMinutes(3)),
                past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofMinutes(30)),
                past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofHours(5)),
                past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofHours(30)));
        MlFeatures f = FeatureExtractor.extract(tx("100.00", "IN", "dev-1", "SUCCESS"), history);
        assertEquals(2, f.txnCount10m());
        assertEquals(3, f.txnCount1h());
        assertEquals(4, f.txnCount24h());
    }

    @Test
    void ratioIsAmountOverRecentAverage() {
        List<ActivityRecord> history = List.of(
                past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofDays(1)),
                past("300.00", "IN", "dev-1", "SUCCESS", Duration.ofDays(2))); // average 200
        assertEquals(5.0, FeatureExtractor.extract(tx("1000.00", "IN", "dev-1", "SUCCESS"), history).amountToAvgRatio());
    }

    @Test
    void failedAttemptsCountHistoryAndCurrent() {
        List<ActivityRecord> history = List.of(
                past("10.00", "IN", "dev-1", "FAILED", Duration.ofMinutes(10)),
                past("10.00", "IN", "dev-1", "SUCCESS", Duration.ofMinutes(20)),
                past("10.00", "IN", "dev-1", "FAILED", Duration.ofHours(3)));
        assertEquals(2, FeatureExtractor.extract(tx("10.00", "IN", "dev-1", "FAILED"), history).failedAttempts1h());
    }

    @Test
    void detectsNewDeviceAndCountryMismatch() {
        List<ActivityRecord> history = List.of(past("100.00", "IN", "dev-1", "SUCCESS", Duration.ofDays(1)));
        MlFeatures known = FeatureExtractor.extract(tx("100.00", "IN", "dev-1", "SUCCESS"), history);
        assertFalse(known.newDevice());
        assertFalse(known.countryMismatch());
        MlFeatures suspicious = FeatureExtractor.extract(tx("100.00", "RU", "dev-9", "SUCCESS"), history);
        assertTrue(suspicious.newDevice());
        assertTrue(suspicious.countryMismatch());
    }
}
