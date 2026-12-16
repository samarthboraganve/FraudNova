package com.fraudnova.fraud.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** One earlier transaction of the same account, taken from the fraud service's own account_activity table. */
public record ActivityRecord(
        String transactionId,
        BigDecimal amount,
        String country,
        String city,
        String deviceId,
        String paymentStatus,
        Instant occurredAt) {

    public boolean failed() {
        return "FAILED".equalsIgnoreCase(paymentStatus);
    }
}
