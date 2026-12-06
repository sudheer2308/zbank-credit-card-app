package com.zbank.rating;

import com.zbank.rating.entity.CreditRating;
import com.zbank.rating.event.ApplicationSubmittedEvent;
import com.zbank.rating.event.CreditScoreCalculatedEvent;
import com.zbank.rating.kafka.RatingEventProducer;
import com.zbank.rating.repository.CreditRatingRepository;
import com.zbank.rating.service.RatingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RatingServiceTest {
    @Mock CreditRatingRepository repository;
    @Mock RatingEventProducer producer;

    private CreditScoreCalculatedEvent publishedEvent() {
        ArgumentCaptor<CreditScoreCalculatedEvent> captor = ArgumentCaptor.forClass(CreditScoreCalculatedEvent.class);
        verify(producer).publish(captor.capture());
        return captor.getValue();
    }

    @Test
    void newApplicationIsScoredStoredAndPublished() {
        when(repository.findByApplicationId("A1")).thenReturn(Optional.empty());
        when(repository.save(any(CreditRating.class))).thenAnswer(i -> i.getArgument(0));

        new RatingService(repository, producer).process(
                new ApplicationSubmittedEvent("A1", "customer1", "hash", new BigDecimal("250000"), 0, null));

        CreditScoreCalculatedEvent e = publishedEvent();
        assertEquals(500, e.score());
        assertEquals("CALCULATED", e.source());
        assertEquals("customer1", e.customerId());
        assertEquals("hash", e.documentId());
    }

    @Test
    void providedScoreIsPublishedAsIs() {
        when(repository.findByApplicationId("A2")).thenReturn(Optional.empty());
        when(repository.save(any(CreditRating.class))).thenAnswer(i -> i.getArgument(0));

        new RatingService(repository, producer).process(
                new ApplicationSubmittedEvent("A2", "customer1", "hash", new BigDecimal("1000"), 0, 720));

        CreditScoreCalculatedEvent e = publishedEvent();
        assertEquals(720, e.score());
        assertEquals("PROVIDED", e.source());
    }

    @Test
    void redeliveredEventRepublishesStoredScoreWithoutRecalculating() {
        CreditRating stored = new CreditRating();
        stored.setApplicationId("A3");
        stored.setCustomerId("customer1");
        stored.setDocumentId("hash");
        stored.setScore(150);
        stored.setSource("CALCULATED");
        when(repository.findByApplicationId("A3")).thenReturn(Optional.of(stored));

        // same application but with a salary that would now give 500: the stored result must win
        new RatingService(repository, producer).process(
                new ApplicationSubmittedEvent("A3", "customer1", "hash", new BigDecimal("999999"), 0, null));

        assertEquals(150, publishedEvent().score());
        verify(repository, never()).save(any());
    }
}
