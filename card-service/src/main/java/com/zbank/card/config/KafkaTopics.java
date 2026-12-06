package com.zbank.card.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopics {
    public static final String SCORE_CALCULATED = "credit-card.score.calculated";
    public static final String CARD_DECISION = "credit-card.decision";

    @Bean NewTopic scoreCalculated() { return TopicBuilder.name(SCORE_CALCULATED).partitions(3).replicas(1).build(); }
    @Bean NewTopic cardDecision() { return TopicBuilder.name(CARD_DECISION).partitions(3).replicas(1).build(); }
}
