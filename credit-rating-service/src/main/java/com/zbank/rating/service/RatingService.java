package com.zbank.rating.service;

import com.zbank.rating.entity.CreditRating;
import com.zbank.rating.event.ApplicationSubmittedEvent;
import com.zbank.rating.event.CreditScoreCalculatedEvent;
import com.zbank.rating.kafka.RatingEventProducer;
import com.zbank.rating.repository.CreditRatingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RatingService {
    private final CreditRatingRepository repository;
    private final RatingEventProducer producer;

    @Transactional
    public void process(ApplicationSubmittedEvent event) {
        // idempotent: Kafka may redeliver; re-publish the stored result instead of recalculating
        CreditRating rating = repository.findByApplicationId(event.applicationId()).orElseGet(CreditRating::new);
        CreditRating recalculated = calculate(event);
        rating.setApplicationId(recalculated.getApplicationId());
        rating.setCustomerId(recalculated.getCustomerId());
        rating.setDocumentId(recalculated.getDocumentId());
        rating.setScore(recalculated.getScore());
        rating.setSource(recalculated.getSource());
        rating.setCalculatedAt(recalculated.getCalculatedAt());
        rating = repository.save(rating);

        producer.publish(new CreditScoreCalculatedEvent(
                rating.getApplicationId(), rating.getCustomerId(), rating.getDocumentId(), rating.getScore(), rating.getSource()));
        log.info("Credit score {} ({}) for application {}", rating.getScore(), rating.getSource(), rating.getApplicationId());
    }

    private CreditRating calculate(ApplicationSubmittedEvent e) {
        CreditScoreRules.ScoreResult result =
                CreditScoreRules.evaluate(e.existingCreditScore(), e.annualSalary(), e.existingCardsCount());
        CreditRating r = new CreditRating();
        r.setApplicationId(e.applicationId());
        r.setCustomerId(e.customerId());
        r.setDocumentId(e.documentId());
        r.setScore(result.score());
        r.setSource(result.source());
        r.setCalculatedAt(LocalDateTime.now());
        return r;
    }
}
