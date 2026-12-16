package com.fraudnova.notification.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.notification.event.EventEnvelope;
import com.fraudnova.notification.event.EventParseException;
import com.fraudnova.notification.event.FraudAlertEvent;
import com.fraudnova.notification.event.Topics;
import com.fraudnova.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class FraudAlertConsumer {

    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;

    public FraudAlertConsumer(ObjectMapper objectMapper, NotificationService notificationService) {
        this.objectMapper = objectMapper;
        this.notificationService = notificationService;
    }

    @KafkaListener(topics = Topics.FRAUD_ALERT)
    public void onMessage(String message) {
        EventEnvelope<FraudAlertEvent> envelope = parse(message);
        notificationService.createForAlert(envelope.eventId(), envelope.payload());
    }

    EventEnvelope<FraudAlertEvent> parse(String message) {
        try {
            EventEnvelope<FraudAlertEvent> envelope = objectMapper.readValue(message,
                    new TypeReference<EventEnvelope<FraudAlertEvent>>() { });
            if (envelope == null || envelope.eventId() == null || envelope.payload() == null
                    || envelope.payload().transactionId() == null) {
                throw new EventParseException("fraud.alert message is missing eventId or payload", null);
            }
            return envelope;
        } catch (JsonProcessingException ex) {
            throw new EventParseException("fraud.alert message is not valid JSON", ex);
        }
    }
}
