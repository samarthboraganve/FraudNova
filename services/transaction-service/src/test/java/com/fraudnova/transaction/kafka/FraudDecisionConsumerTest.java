package com.fraudnova.transaction.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.transaction.event.EventParseException;
import com.fraudnova.transaction.event.FraudDecisionEvent;
import com.fraudnova.transaction.service.TransactionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FraudDecisionConsumerTest {

    @Mock TransactionService transactionService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private static final String VALID = """
            {"eventId":"e-1","eventType":"FraudDecision","occurredAt":"2026-11-20T10:00:00Z","version":1,
             "payload":{"transactionId":"TXN-1","finalScore":72,"riskCategory":"HIGH","decision":"REVIEW",
                        "mlAvailable":false,"reason":"Rule score 72"}}""";

    @Test
    void parsesTheEnvelopeAndAppliesTheDecision() {
        FraudDecisionConsumer consumer = new FraudDecisionConsumer(mapper, transactionService);

        consumer.onMessage(VALID);

        verify(transactionService).applyDecision("TXN-1", "REVIEW", "Rule score 72");
    }

    @Test
    void parseExposesEveryField() {
        FraudDecisionEvent event = new FraudDecisionConsumer(mapper, transactionService).parse(VALID);
        assertEquals(72, event.finalScore());
        assertEquals("HIGH", event.riskCategory());
    }

    @Test
    void invalidJsonIsRejectedWithoutTouchingTheService() {
        FraudDecisionConsumer consumer = new FraudDecisionConsumer(mapper, transactionService);
        assertThrows(EventParseException.class, () -> consumer.onMessage("{not json"));
        verify(transactionService, never()).applyDecision(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void messageWithoutPayloadIsRejected() {
        FraudDecisionConsumer consumer = new FraudDecisionConsumer(mapper, transactionService);
        assertThrows(EventParseException.class, () -> consumer.onMessage("{\"eventId\":\"x\",\"payload\":null}"));
    }
}
