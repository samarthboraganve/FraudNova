package com.fraudnova.fraud.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Time-window helper shared by the rules and the ML feature extractor. */
public final class HistoryWindow {

    private HistoryWindow() {
    }

    /** Records with occurredAt in [end - window, end]. Later events are ignored (they are "the future"). */
    public static List<ActivityRecord> within(List<ActivityRecord> history, Instant end, Duration window) {
        Instant from = end.minus(window);
        return history.stream()
                .filter(r -> !r.occurredAt().isBefore(from) && !r.occurredAt().isAfter(end))
                .toList();
    }
}
