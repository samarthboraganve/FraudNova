package com.fraudnova.transaction.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fraudnova.transaction.entity.Channel;
import com.fraudnova.transaction.entity.PaymentStatus;
import com.fraudnova.transaction.entity.Transaction;
import com.fraudnova.transaction.entity.TransactionStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** What the API returns. The entity itself is never exposed. statusHistory is only filled on the detail endpoint. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TransactionResponse(
        String transactionId,
        String accountId,
        String maskedInstrument,
        BigDecimal amount,
        String currency,
        String merchantName,
        String merchantCategory,
        String country,
        String city,
        String deviceId,
        Channel channel,
        PaymentStatus paymentStatus,
        TransactionStatus status,
        Instant occurredAt,
        Instant createdAt,
        Instant updatedAt,
        List<StatusHistoryResponse> statusHistory) {

    public static TransactionResponse from(Transaction t) {
        return from(t, null);
    }

    public static TransactionResponse from(Transaction t, List<StatusHistoryResponse> history) {
        return new TransactionResponse(t.getTransactionId(), t.getAccountId(), t.getMaskedInstrument(), t.getAmount(),
                t.getCurrency(), t.getMerchantName(), t.getMerchantCategory(), t.getCountry(), t.getCity(), t.getDeviceId(),
                t.getChannel(), t.getPaymentStatus(), t.getStatus(), t.getOccurredAt(), t.getCreatedAt(), t.getUpdatedAt(), history);
    }
}
