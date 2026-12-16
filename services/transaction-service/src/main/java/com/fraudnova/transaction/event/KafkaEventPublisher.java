package com.fraudnova.transaction.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends OutboundEvents to Kafka only AFTER the surrounding database transaction commits, so we never
 * announce a transaction that was rolled back. (fallbackExecution = true: with no transaction, send at once.)
 * Remaining gap: the commit can succeed and the send fail; StuckTransactionRepublisher heals that.
 */
@Component
public class KafkaEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publish(OutboundEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event.envelope());
            kafkaTemplate.send(event.topic(), event.key(), json).whenComplete((result, ex) -> {
                if (ex != null) {
                    log.error("Failed to publish {} to {} (key={})", event.envelope().eventType(), event.topic(), event.key(), ex);
                } else {
                    log.debug("Published {} to {} partition {} offset {}", event.envelope().eventType(), event.topic(),
                            result.getRecordMetadata().partition(), result.getRecordMetadata().offset());
                }
            });
        } catch (JsonProcessingException ex) {
            log.error("Could not serialise event {}", event.envelope().eventId(), ex);
        }
    }
}
