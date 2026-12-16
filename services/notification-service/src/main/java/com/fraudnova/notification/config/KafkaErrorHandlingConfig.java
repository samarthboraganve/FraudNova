package com.fraudnova.notification.config;

import com.fraudnova.notification.event.EventParseException;
import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * A failing message is retried 3 times (1 second apart), then published to "<topic>.DLT" so one poison
 * message cannot block the partition. Bad JSON and unknown decisions are never retried.
 * Spring Boot automatically applies this CommonErrorHandler bean to every @KafkaListener.
 */
@Configuration
public class KafkaErrorHandlingConfig {

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaOperations<Object, Object> kafkaOperations) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaOperations,
                (record, ex) -> new TopicPartition(record.topic() + ".DLT", -1)); // -1 = let the producer pick the partition
        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 3L));
        handler.addNotRetryableExceptions(EventParseException.class, IllegalArgumentException.class);
        return handler;
    }
}
