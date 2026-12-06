package com.zbank.card.kafka;

import com.zbank.card.config.KafkaTopics;
import com.zbank.card.event.CardDecisionEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CardEventProducer {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publish(CardDecisionEvent event) {
        kafkaTemplate.send(KafkaTopics.CARD_DECISION, event.applicationId(), event);
    }
}
