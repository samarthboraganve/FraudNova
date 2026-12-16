package com.fraudnova.fraud.ml;

import com.fraudnova.fraud.domain.ActivityRecord;
import com.fraudnova.fraud.domain.HistoryWindow;
import com.fraudnova.fraud.domain.TransactionFacts;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

/** Turns a transaction plus the account's history into the ML feature vector (pure, unit-tested). */
public final class FeatureExtractor {

    private FeatureExtractor() {
    }

    public static MlFeatures extract(TransactionFacts tx, List<ActivityRecord> history) {
        Instant t = tx.occurredAt();
        List<ActivityRecord> last30d = HistoryWindow.within(history, t, Duration.ofDays(30));

        double amount = tx.amount().doubleValue();
        double avg = last30d.isEmpty() ? 0.0
                : last30d.stream().mapToDouble(r -> r.amount().doubleValue()).average().orElse(0.0);
        double ratio = avg > 0 ? Math.round(amount / avg * 10000.0) / 10000.0 : 1.0;

        int c10m = HistoryWindow.within(history, t, Duration.ofMinutes(10)).size() + 1;
        int c1h = HistoryWindow.within(history, t, Duration.ofHours(1)).size() + 1;
        int c24h = HistoryWindow.within(history, t, Duration.ofHours(24)).size() + 1;
        int failed1h = (int) HistoryWindow.within(history, t, Duration.ofHours(1)).stream()
                .filter(ActivityRecord::failed).count() + (tx.failed() ? 1 : 0);

        boolean newDevice = tx.deviceId() != null
                && last30d.stream().noneMatch(r -> tx.deviceId().equals(r.deviceId()));
        boolean countryMismatch = !last30d.isEmpty()
                && last30d.stream().noneMatch(r -> r.country().equalsIgnoreCase(tx.country()));

        return new MlFeatures(
                amount, ratio,
                t.atZone(ZoneOffset.UTC).getHour(),
                t.atZone(ZoneOffset.UTC).getDayOfWeek().getValue(),
                c10m, c1h, c24h, failed1h, newDevice, countryMismatch,
                tx.merchantCategory());
    }
}
