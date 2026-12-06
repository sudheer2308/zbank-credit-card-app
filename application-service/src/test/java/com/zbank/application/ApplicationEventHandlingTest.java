package com.zbank.application;

import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.entity.CardApplication;
import com.zbank.application.event.CardDecisionEvent;
import com.zbank.application.event.CreditScoreCalculatedEvent;
import com.zbank.application.kafka.ApplicationEventProducer;
import com.zbank.application.repository.CardApplicationRepository;
import com.zbank.application.security.DocumentHasher;
import com.zbank.application.security.FieldEncryptor;
import com.zbank.application.service.ApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationEventHandlingTest {
    @Mock CardApplicationRepository repository;
    @Mock ApplicationEventProducer producer;
    ApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ApplicationService(repository, producer,
                new FieldEncryptor("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="), new DocumentHasher("test-hash-key-0123456789"));
    }

    private CardApplication submitted() {
        CardApplication a = new CardApplication();
        a.setId("A1");
        a.setCustomerId("customer1");
        a.setStatus(ApplicationStatus.SUBMITTED);
        return a;
    }

    @Test
    void scoreEventUpdatesScoreButKeepsStatus() {
        CardApplication app = submitted();
        when(repository.findById("A1")).thenReturn(Optional.of(app));

        service.applyCreditScore(new CreditScoreCalculatedEvent("A1", "customer1", "hash", 500, "CALCULATED"));

        assertEquals(500, app.getCreditScore());
        assertEquals(ApplicationStatus.SUBMITTED, app.getStatus());
        verify(repository).save(app);
    }

    @Test
    void approvedDecisionStoresCardDetails() {
        CardApplication app = submitted();
        when(repository.findById("A1")).thenReturn(Optional.of(app));

        service.applyDecision(new CardDecisionEvent("A1", "APPROVED", 500, "PLATINUM",
                new BigDecimal("40000"), "**** **** **** 1234", "Card approved"));

        assertEquals(ApplicationStatus.APPROVED, app.getStatus());
        assertEquals("PLATINUM", app.getCardType());
        assertEquals(new BigDecimal("40000"), app.getCreditLimit());
        assertEquals("**** **** **** 1234", app.getCardNumberMasked());
        assertNotNull(app.getUpdatedAt());
    }

    @Test
    void additionalDocumentsDecisionHasNoCard() {
        CardApplication app = submitted();
        when(repository.findById("A1")).thenReturn(Optional.of(app));

        service.applyDecision(new CardDecisionEvent("A1", "ADDITIONAL_DOCUMENTS_REQUIRED", 50, null, null, null, "Low score"));

        assertEquals(ApplicationStatus.ADDITIONAL_DOCUMENTS_REQUIRED, app.getStatus());
        assertNull(app.getCardType());
        assertNull(app.getCardNumberMasked());
    }

    @Test
    void eventForUnknownApplicationIsIgnored() {
        when(repository.findById("nope")).thenReturn(Optional.empty());

        service.applyDecision(new CardDecisionEvent("nope", "APPROVED", 500, "PLATINUM", BigDecimal.TEN, "x", "y"));

        verify(repository, never()).save(any());
    }
}
