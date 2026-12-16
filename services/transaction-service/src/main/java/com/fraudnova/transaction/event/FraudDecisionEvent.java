package com.fraudnova.transaction.event;

/** Contract with fraud-service. decision is ALLOW, REVIEW or BLOCK. */
public record FraudDecisionEvent(
        String transactionId,
        int finalScore,
        String riskCategory,
        String decision,
        boolean mlAvailable,
        String reason) {
}
