package com.example.kafka.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {
    
    @Bean
    public NewTopic voteEventsTopic() {
        return TopicBuilder.name("vote-events")
                .partitions(6)
                .replicas(1)
                .build();
    }
    
    @Bean
    public NewTopic chatMessagesTopic() {
        return TopicBuilder.name("chat-messages")
                .partitions(12)
                .replicas(1)
                .build();
    }
}