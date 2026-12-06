package com.zbank.application;

import com.zbank.application.dto.ApplicationResponse;
import com.zbank.application.dto.ApplyRequest;
import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.entity.CardApplication;
import com.zbank.application.entity.DocumentType;
import com.zbank.application.entity.EmploymentType;
import com.zbank.application.event.ApplicationSubmittedEvent;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.kafka.ApplicationEventProducer;
import com.zbank.application.repository.CardApplicationRepository;
import com.zbank.application.security.DocumentHasher;
import com.zbank.application.security.FieldEncryptor;
import com.zbank.application.service.ApplicationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApplicationServiceTest {
    static final String DATA_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @Mock CardApplicationRepository repository;
    @Mock ApplicationEventProducer producer;
    FieldEncryptor encryptor = new FieldEncryptor(DATA_KEY);
    DocumentHasher hasher = new DocumentHasher("test-hash-key-0123456789");
    ApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ApplicationService(repository, producer, encryptor, hasher);
    }

    private ApplyRequest request(LocalDate dob) {
        return new ApplyRequest("John", "Doe", dob, "john@x.com", "+911234567890", EmploymentType.SALARIED,
                "Acme", new BigDecimal("120000"), 1, null, DocumentType.PASSPORT, "P1234567");
    }

    @Test
    void rejectsUnderageApplicant() {
        assertThrows(BusinessException.class, () -> service.apply(request(LocalDate.now().minusYears(17)), "customer1"));
        verifyNoInteractions(producer);
    }

    @Test
    void rejectsDuplicateActiveApplication() {
        when(repository.existsByDocumentTypeAndDocumentNumberHashAndStatusIn(any(), any(), any())).thenReturn(true);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.apply(request(LocalDate.of(1990, 1, 1)), "customer1"));
        assertTrue(ex.getMessage().contains("active application"));
    }

    @Test
    void savesEncryptedDocumentAndPublishesOnlyTheHash() {
        when(repository.existsByDocumentTypeAndDocumentNumberHashAndStatusIn(any(), any(), any())).thenReturn(false);

        ApplicationResponse response = service.apply(request(LocalDate.of(1990, 1, 1)), "customer1");

        assertEquals(ApplicationStatus.SUBMITTED, response.status());
        ArgumentCaptor<CardApplication> saved = ArgumentCaptor.forClass(CardApplication.class);
        verify(repository).save(saved.capture());
        assertNotEquals("P1234567", saved.getValue().getDocumentNumberEnc());
        assertEquals("P1234567", encryptor.decrypt(saved.getValue().getDocumentNumberEnc()));
        assertEquals("customer1", saved.getValue().getCustomerId());

        ArgumentCaptor<ApplicationSubmittedEvent> event = ArgumentCaptor.forClass(ApplicationSubmittedEvent.class);
        verify(producer).publishSubmitted(event.capture());
        assertEquals(hasher.hash("P1234567"), event.getValue().documentId());
        assertEquals("customer1", event.getValue().customerId());
    }

    @Test
    void customerCannotReadSomeoneElsesApplication() {
        CardApplication app = new CardApplication();
        app.setId("A1");
        app.setCustomerId("customer1");
        app.setStatus(ApplicationStatus.SUBMITTED);
        when(repository.findById("A1")).thenReturn(Optional.of(app));

        assertThrows(BusinessException.class, () -> service.get("A1", "customer2", false));
        assertEquals("A1", service.get("A1", "customer1", false).applicationId());
        assertEquals("A1", service.get("A1", "admin", true).applicationId());
    }
}
