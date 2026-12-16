package com.fraudnova.transaction.dto;

import java.math.BigDecimal;

/** fraudDetectionRate = (flagged + blocked) / analysed transactions, as a percentage. */
public record TransactionStats(long total, BigDecimal totalAmount, long underAnalysis, long approved,
                               long flagged, long blocked, double fraudDetectionRate) {
}
