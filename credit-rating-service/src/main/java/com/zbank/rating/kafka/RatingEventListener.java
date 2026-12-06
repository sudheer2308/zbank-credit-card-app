package com.zbank.rating.kafka;

import com.zbank.rating.config.KafkaTopics;
import com.zbank.rating.event.ApplicationSubmittedEvent;
import com.zbank.rating.service.RatingService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RatingEventListener {
    private final RatingService service;

    @KafkaListener(topics = KafkaTopics.APPLICATION_SUBMITTED,
            properties = "spring.json.value.default.type=com.zbank.rating.event.ApplicationSubmittedEvent")
    public void onApplicationSubmitted(ApplicationSubmittedEvent event) {
        service.process(event);
    }
}
