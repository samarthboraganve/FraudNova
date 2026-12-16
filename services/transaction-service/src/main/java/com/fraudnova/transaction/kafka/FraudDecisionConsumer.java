package com.fraudnova.transaction.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.transaction.event.EventEnvelope;
import com.fraudnova.transaction.event.EventParseException;
import com.fraudnova.transaction.event.FraudDecisionEvent;
import com.fraudnova.transaction.event.Topics;
import com.fraudnova.transaction.service.TransactionService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Consumes fraud decisions and updates transaction statuses. Messages are plain JSON strings parsed here
 * on purpose: it avoids Spring's JsonDeserializer type-header problems between independent services.
 */
@Component
public class FraudDecisionConsumer {

    private final ObjectMapper objectMapper;
    private final TransactionService transactionService;

    public FraudDecisionConsumer(ObjectMapper objectMapper, TransactionService transactionService) {
        this.objectMapper = objectMapper;
        this.transactionService = transactionService;
    }

    @KafkaListener(topics = Topics.FRAUD_DECISION)
    public void onMessage(String message) {
        FraudDecisionEvent event = parse(message);
        transactionService.applyDecision(event.transactionId(), event.decision(), event.reason());
    }

    FraudDecisionEvent parse(String message) {
        try {
            EventEnvelope<FraudDecisionEvent> envelope = objectMapper.readValue(message,
                    new TypeReference<EventEnvelope<FraudDecisionEvent>>() { });
            if (envelope == null || envelope.payload() == null || envelope.payload().transactionId() == null) {
                throw new EventParseException("fraud.decision message has no payload", null);
            }
            return envelope.payload();
        } catch (JsonProcessingException ex) {
            throw new EventParseException("fraud.decision message is not valid JSON", ex);
        }
    }
}
