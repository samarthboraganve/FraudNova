package com.fraudnova.fraud.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fraudnova.fraud.event.EventEnvelope;
import com.fraudnova.fraud.event.EventParseException;
import com.fraudnova.fraud.event.Topics;
import com.fraudnova.fraud.event.TransactionCreatedEvent;
import com.fraudnova.fraud.service.FraudAnalysisService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TransactionCreatedConsumer {

    private final ObjectMapper objectMapper;
    private final FraudAnalysisService analysisService;

    public TransactionCreatedConsumer(ObjectMapper objectMapper, FraudAnalysisService analysisService) {
        this.objectMapper = objectMapper;
        this.analysisService = analysisService;
    }

    @KafkaListener(topics = Topics.TRANSACTION_CREATED)
    public void onMessage(String message) {
        analysisService.analyze(parse(message));
    }

    TransactionCreatedEvent parse(String message) {
        try {
            EventEnvelope<TransactionCreatedEvent> envelope = objectMapper.readValue(message,
                    new TypeReference<EventEnvelope<TransactionCreatedEvent>>() { });
            TransactionCreatedEvent p = envelope == null ? null : envelope.payload();
            if (p == null || p.transactionId() == null || p.accountId() == null || p.amount() == null
                    || p.country() == null || p.city() == null || p.paymentStatus() == null) {
                throw new EventParseException("transaction.created message is missing required fields", null);
            }
            return p;
        } catch (JsonProcessingException ex) {
            throw new EventParseException("transaction.created message is not valid JSON", ex);
        }
    }
}
