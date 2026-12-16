package com.fraudnova.transaction.dto;

import com.fraudnova.transaction.entity.TransactionStatusHistory;

import java.time.Instant;

public record StatusHistoryResponse(String oldStatus, String newStatus, String reason, Instant changedAt) {

    public static StatusHistoryResponse from(TransactionStatusHistory h) {
        return new StatusHistoryResponse(h.getOldStatus(), h.getNewStatus(), h.getReason(), h.getChangedAt());
    }
}
