package com.fraudnova.fraud.domain;

import java.math.BigDecimal;
import java.time.Instant;

/** The transaction currently being analysed, reduced to what the rules and the ML model need. */
public record TransactionFacts(
        String transactionId,
        String accountId,
        BigDecimal amount,
        String country,
        String city,
        String deviceId,
        String paymentStatus,
        String merchantCategory,
        Instant occurredAt) {

    public boolean failed() {
        return "FAILED".equalsIgnoreCase(paymentStatus);
    }
}
