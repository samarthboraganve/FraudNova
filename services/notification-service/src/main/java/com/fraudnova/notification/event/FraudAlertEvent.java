package com.fraudnova.notification.event;

/** Contract with notification-service. Contains no personal data: only synthetic ids and the score summary. */
public record FraudAlertEvent(
        Long alertId,
        String transactionId,
        String accountId,
        String severity,
        int finalScore,
        String riskCategory,
        String decision,
        String summary) {
}
