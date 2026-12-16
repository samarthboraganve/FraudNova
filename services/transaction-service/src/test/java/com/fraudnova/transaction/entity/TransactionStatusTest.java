package com.fraudnova.transaction.entity;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransactionStatusTest {

    @Test
    void mapsEveryFraudDecision() {
        assertEquals(TransactionStatus.APPROVED, TransactionStatus.fromDecision("ALLOW"));
        assertEquals(TransactionStatus.FLAGGED, TransactionStatus.fromDecision("REVIEW"));
        assertEquals(TransactionStatus.BLOCKED, TransactionStatus.fromDecision("BLOCK"));
    }

    @Test
    void rejectsUnknownOrMissingDecision() {
        assertThrows(IllegalArgumentException.class, () -> TransactionStatus.fromDecision("MAYBE"));
        assertThrows(IllegalArgumentException.class, () -> TransactionStatus.fromDecision(null));
    }
}
