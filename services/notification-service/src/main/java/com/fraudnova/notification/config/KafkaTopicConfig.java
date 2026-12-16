package com.fraudnova.notification.config;

import com.fraudnova.notification.event.Topics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic fraudAlertTopic() {
        return TopicBuilder.name(Topics.FRAUD_ALERT).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic fraudAlertDeadLetterTopic() {
        return TopicBuilder.name(Topics.FRAUD_ALERT + ".DLT").partitions(1).replicas(1).build();
    }
}
