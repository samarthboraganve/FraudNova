package com.fraudnova.transaction.event;

import java.math.BigDecimal;
import java.time.Instant;

/** Contract with fraud-service. Contains no card data, only the synthetic account id. */
public record TransactionCreatedEvent(
        String transactionId,
        String accountId,
        BigDecimal amount,
        String currency,
        String merchantCategory,
        String country,
        String city,
        String deviceId,
        String channel,
        String paymentStatus,
        Instant occurredAt) {
}
