package com.zbank.application.kafka;

import com.zbank.application.config.KafkaTopics;
import com.zbank.application.event.CardDecisionEvent;
import com.zbank.application.event.CreditScoreCalculatedEvent;
import com.zbank.application.service.ApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ApplicationEventListener {
    private final ApplicationService service;

    @KafkaListener(topics = KafkaTopics.SCORE_CALCULATED,
            properties = "spring.json.value.default.type=com.zbank.application.event.CreditScoreCalculatedEvent")
    public void onScore(CreditScoreCalculatedEvent event) {
        service.applyCreditScore(event);
    }

    @KafkaListener(topics = KafkaTopics.CARD_DECISION,
            properties = "spring.json.value.default.type=com.zbank.application.event.CardDecisionEvent")
    public void onDecision(CardDecisionEvent event) {
        service.applyDecision(event);
    }
}
