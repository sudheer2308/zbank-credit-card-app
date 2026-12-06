package com.zbank.card.kafka;

import com.zbank.card.config.KafkaTopics;
import com.zbank.card.event.CreditScoreCalculatedEvent;
import com.zbank.card.service.CardService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class CardEventListener {
    private final CardService service;

    @KafkaListener(topics = KafkaTopics.SCORE_CALCULATED,
            properties = "spring.json.value.default.type=com.zbank.card.event.CreditScoreCalculatedEvent")
    public void onScore(CreditScoreCalculatedEvent event) {
        service.decide(event);
    }
}
