package com.fraudnova.notification.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.notification.event.EventParseException;
import com.fraudnova.notification.event.FraudAlertEvent;
import com.fraudnova.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FraudAlertConsumerTest {

    @Mock NotificationService notificationService;
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

    private static final String VALID = """
            {"eventId":"evt-9","eventType":"FraudAlertRaised","occurredAt":"2026-11-20T10:00:00Z","version":1,
             "payload":{"alertId":5,"transactionId":"TXN-1","accountId":"ACC-1","severity":"CRITICAL",
                        "finalScore":91,"riskCategory":"CRITICAL","decision":"BLOCK","summary":"Rule score 91"}}""";

    @Test
    void passesTheEventIdAndPayloadToTheService() {
        new FraudAlertConsumer(mapper, notificationService).onMessage(VALID);

        ArgumentCaptor<FraudAlertEvent> captor = ArgumentCaptor.forClass(FraudAlertEvent.class);
        verify(notificationService).createForAlert(org.mockito.ArgumentMatchers.eq("evt-9"), captor.capture());
        assertEquals("CRITICAL", captor.getValue().severity());
        assertEquals(91, captor.getValue().finalScore());
    }

    @Test
    void messageWithoutEventIdIsRejected() {
        FraudAlertConsumer consumer = new FraudAlertConsumer(mapper, notificationService);
        assertThrows(EventParseException.class, () -> consumer.onMessage("{\"payload\":{\"transactionId\":\"TXN-1\"}}"));
    }

    @Test
    void invalidJsonIsRejected() {
        FraudAlertConsumer consumer = new FraudAlertConsumer(mapper, notificationService);
        assertThrows(EventParseException.class, () -> consumer.onMessage("nope"));
    }
}
