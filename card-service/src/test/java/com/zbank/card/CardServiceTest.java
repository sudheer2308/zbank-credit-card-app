package com.zbank.card;

import com.zbank.card.config.DemoProperties;
import com.zbank.card.dto.ChangePinRequest;
import com.zbank.card.dto.ChangePinResponse;
import com.zbank.card.entity.Card;
import com.zbank.card.entity.CardAuditLog;
import com.zbank.card.entity.CardStatus;
import com.zbank.card.entity.CardType;
import com.zbank.card.event.CardDecisionEvent;
import com.zbank.card.event.CreditScoreCalculatedEvent;
import com.zbank.card.exception.BusinessException;
import com.zbank.card.kafka.CardEventProducer;
import com.zbank.card.repository.CardAuditLogRepository;
import com.zbank.card.repository.CardRepository;
import com.zbank.card.repository.CardTransactionControlRepository;
import com.zbank.card.repository.CardTransactionRepository;
import com.zbank.card.service.StatementExporter;
import com.zbank.card.security.DocumentHasher;
import com.zbank.card.service.CardNumberGenerator;
import com.zbank.card.service.CardService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardServiceTest {
    @Mock CardRepository cardRepository;
    @Mock CardAuditLogRepository auditRepository;
    @Mock CardEventProducer producer;
    @Mock CardTransactionControlRepository controlRepository;
    @Mock CardTransactionRepository transactionRepository;

    final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    final CardNumberGenerator generator = new CardNumberGenerator();
    final DocumentHasher hasher = new DocumentHasher("test-hash-key-0123456789");
    CardService service;

    static final String NUMBER = "5300001234567893";

    @BeforeEach
    void setUp() {
        service = new CardService(cardRepository, auditRepository, producer, encoder, generator, hasher, new DemoProperties(false), controlRepository, transactionRepository, new StatementExporter());
    }

    private Card card() {
        Card c = new Card();
        c.setCardNumber(NUMBER);
        c.setDocumentId(hasher.hash("DOC12345"));
        c.setCustomerId("customer1");
        c.setPinHash(encoder.encode("4821"));
        c.setStatus(CardStatus.ACTIVE);
        c.setCardType(CardType.PLATINUM);
        return c;
    }

    @Test
    void approvesAndIssuesPlatinumCard() {
        when(cardRepository.existsByApplicationId("A1")).thenReturn(false);
        when(cardRepository.existsByCardNumber(any())).thenReturn(false);

        service.decide(new CreditScoreCalculatedEvent("A1", "customer1", hasher.hash("DOC12345"), 500, "CALCULATED"));

        ArgumentCaptor<CardDecisionEvent> captor = ArgumentCaptor.forClass(CardDecisionEvent.class);
        verify(producer).publish(captor.capture());
        assertEquals("APPROVED", captor.getValue().decision());
        assertEquals("PLATINUM", captor.getValue().cardType());
        verify(cardRepository).save(any(Card.class));
    }

    @Test
    void requestsDocumentsWhenScoreIsTooLow() {
        when(cardRepository.existsByApplicationId("A2")).thenReturn(false);

        service.decide(new CreditScoreCalculatedEvent("A2", "customer1", hasher.hash("DOC12345"), 50, "CALCULATED"));

        ArgumentCaptor<CardDecisionEvent> captor = ArgumentCaptor.forClass(CardDecisionEvent.class);
        verify(producer).publish(captor.capture());
        assertEquals("ADDITIONAL_DOCUMENTS_REQUIRED", captor.getValue().decision());
        verify(cardRepository, never()).save(any());
    }

    @Test
    void changesPinAndWritesAudit() {
        Card c = card();
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));

        ChangePinResponse response = service.changePin(new ChangePinRequest(NUMBER, "4821", "doc12345", "7391", "7391"), "customer1");

        assertEquals("PIN GENERATED", response.auditEvent());
        assertTrue(c.isPinChanged());
        assertTrue(encoder.matches("7391", c.getPinHash()));
        ArgumentCaptor<CardAuditLog> audit = ArgumentCaptor.forClass(CardAuditLog.class);
        verify(auditRepository).save(audit.capture());
        assertEquals("PIN GENERATED", audit.getValue().getEvent());
    }

    @Test
    void rejectsMismatchedConfirmPin() {
        assertThrows(BusinessException.class,
                () -> service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7392"), "customer1"));
        verifyNoInteractions(cardRepository);
    }

    @Test
    void wrongFirstPinCountsAsFailedAttemptAndBlocksAfterThree() {
        Card c = card();
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));
        ChangePinRequest bad = new ChangePinRequest(NUMBER, "0000", "DOC12345", "7391", "7391");

        for (int i = 0; i < 3; i++) assertThrows(BusinessException.class, () -> service.changePin(bad, "customer1"));

        assertEquals(CardStatus.BLOCKED, c.getStatus());
        assertFalse(c.isPinChanged());
    }

    @Test
    void rejectsSecondPinChange() {
        Card c = card();
        c.setPinChanged(true);
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));
        assertThrows(BusinessException.class,
                () -> service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7391"), "customer1"));
    }

    @Test
    void nonOwnerCannotChangePinAndDoesNotBurnAttempts() {
        Card c = card();
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));
        ChangePinRequest req = new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7391");

        assertThrows(BusinessException.class, () -> service.changePin(req, "customer2"));

        assertEquals(0, c.getFailedAttempts());
        assertFalse(c.isPinChanged());
    }

    @Test
    void cardLookupIsRestrictedToOwnerOrAdmin() {
        Card c = card();
        c.setApplicationId("A1");
        c.setCreditLimit(java.math.BigDecimal.TEN);
        when(cardRepository.findByApplicationId("A1")).thenReturn(Optional.of(c));

        assertThrows(BusinessException.class, () -> service.getByApplication("A1", "customer2", false));
        assertEquals("A1", service.getByApplication("A1", "customer1", false).applicationId());
        assertEquals("A1", service.getByApplication("A1", "admin", true).applicationId());
    }
}
