package com.fraudnova.fraud.config;

import com.fraudnova.fraud.event.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic transactionCreatedTopic() {
        return TopicBuilder.name(Topics.TRANSACTION_CREATED).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic transactionCreatedDeadLetterTopic() {
        return TopicBuilder.name(Topics.TRANSACTION_CREATED + ".DLT").partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic fraudDecisionTopic() {
        return TopicBuilder.name(Topics.FRAUD_DECISION).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudAlertTopic() {
        return TopicBuilder.name(Topics.FRAUD_ALERT).partitions(3).replicas(1).build();
    }
}
