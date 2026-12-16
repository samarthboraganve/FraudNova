package com.fraudnova.transaction.config;

import com.fraudnova.transaction.event.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/** Spring's KafkaAdmin creates these topics at startup if they do not exist (declaring them twice is harmless). */
@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic transactionCreatedTopic() {
        return TopicBuilder.name(Topics.TRANSACTION_CREATED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudDecisionTopic() {
        return TopicBuilder.name(Topics.FRAUD_DECISION).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudDecisionDeadLetterTopic() {
        return TopicBuilder.name(Topics.FRAUD_DECISION + ".DLT").partitions(1).replicas(1).build();
    }
}
