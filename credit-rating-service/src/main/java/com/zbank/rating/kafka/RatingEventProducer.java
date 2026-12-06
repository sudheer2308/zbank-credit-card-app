package com.zbank.rating.kafka;

import com.zbank.rating.config.KafkaTopics;
import com.zbank.rating.event.CreditScoreCalculatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RatingEventProducer {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publish(CreditScoreCalculatedEvent event) {
        kafkaTemplate.send(KafkaTopics.SCORE_CALCULATED, event.applicationId(), event);
    }
}
