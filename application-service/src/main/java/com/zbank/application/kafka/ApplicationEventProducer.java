package com.zbank.application.kafka;

import com.zbank.application.config.KafkaTopics;
import com.zbank.application.event.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ApplicationEventProducer {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public void publishSubmitted(ApplicationSubmittedEvent event) {
        kafkaTemplate.send(KafkaTopics.APPLICATION_SUBMITTED, event.applicationId(), event)
                .whenComplete((r, ex) -> {
                    if (ex != null) log.error("Failed to publish {}", event, ex);
                    else log.info("Published ApplicationSubmitted {}", event.applicationId());
                });
    }
}
