package com.fraudnova.transaction.entity;

public enum TransactionStatus {
    UNDER_ANALYSIS, APPROVED, FLAGGED, BLOCKED;

    /** Maps the fraud-service decision to the transaction's lifecycle status. */
    public static TransactionStatus fromDecision(String decision) {
        if (decision == null) {
            throw new IllegalArgumentException("Fraud decision is missing");
        }
        return switch (decision) {
            case "ALLOW" -> APPROVED;
            case "REVIEW" -> FLAGGED;
            case "BLOCK" -> BLOCKED;
            default -> throw new IllegalArgumentException("Unknown fraud decision: " + decision);
        };
    }
}
