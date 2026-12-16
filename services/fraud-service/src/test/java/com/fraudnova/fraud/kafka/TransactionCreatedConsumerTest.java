package com.fraudnova.fraud.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.fraud.event.EventParseException;
import com.fraudnova.fraud.event.TransactionCreatedEvent;
import com.fraudnova.fraud.service.FraudAnalysisService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TransactionCreatedConsumerTest {

    @Mock FraudAnalysisService analysisService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private static final String VALID = """
            {"eventId":"e-1","eventType":"TransactionCreated","occurredAt":"2026-11-20T10:00:00Z","version":1,
             "payload":{"transactionId":"TXN-1","accountId":"ACC-1","amount":2499.50,"currency":"INR",
                        "merchantCategory":"GROCERY","country":"IN","city":"Bengaluru","deviceId":"dev-1",
                        "channel":"WEB","paymentStatus":"SUCCESS","occurredAt":"2026-11-20T09:59:58Z"}}""";

    @Test
    void parsesTheEnvelopeAndAnalysesThePayload() {
        new TransactionCreatedConsumer(mapper, analysisService).onMessage(VALID);

        ArgumentCaptor<TransactionCreatedEvent> captor = ArgumentCaptor.forClass(TransactionCreatedEvent.class);
        verify(analysisService).analyze(captor.capture());
        assertEquals("TXN-1", captor.getValue().transactionId());
        assertEquals(new BigDecimal("2499.50"), captor.getValue().amount());
        assertEquals(Instant.parse("2026-11-20T09:59:58Z"), captor.getValue().occurredAt());
    }

    @Test
    void messageMissingRequiredFieldsIsRejected() {
        String incomplete = "{\"eventId\":\"e\",\"payload\":{\"transactionId\":\"TXN-1\"}}";
        TransactionCreatedConsumer consumer = new TransactionCreatedConsumer(mapper, analysisService);
        assertThrows(EventParseException.class, () -> consumer.onMessage(incomplete));
        verify(analysisService, never()).analyze(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void invalidJsonIsRejected() {
        TransactionCreatedConsumer consumer = new TransactionCreatedConsumer(mapper, analysisService);
        assertThrows(EventParseException.class, () -> consumer.onMessage("{broken"));
    }
}
