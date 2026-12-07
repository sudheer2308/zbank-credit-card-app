package com.zbank.card;

import com.zbank.card.config.DemoProperties;
import com.zbank.card.dto.ChangePinRequest;
import com.zbank.card.entity.Card;
import com.zbank.card.entity.CardStatus;
import com.zbank.card.entity.CardType;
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
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CardServiceEdgeCaseTest {
    static final String NUMBER = "5300001234567893";

    @Mock CardRepository cardRepository;
    @Mock CardAuditLogRepository auditRepository;
    @Mock CardEventProducer producer;
    @Mock CardTransactionControlRepository controlRepository;
    @Mock CardTransactionRepository transactionRepository;
    final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    final DocumentHasher hasher = new DocumentHasher("test-hash-key-0123456789");
    CardService service;

    @BeforeEach
    void setUp() {
        service = new CardService(cardRepository, auditRepository, producer, encoder, new CardNumberGenerator(), hasher,
                new DemoProperties(false), controlRepository, transactionRepository, new StatementExporter());
    }

    private Card card() {
        Card c = new Card();
        c.setCardNumber(NUMBER);
        c.setCustomerId("customer1");
        c.setDocumentId(hasher.hash("DOC12345"));
        c.setPinHash(encoder.encode("4821"));
        c.setStatus(CardStatus.ACTIVE);
        c.setCardType(CardType.GOLD);
        return c;
    }

    private HttpStatus statusOf(Runnable action) {
        return assertThrows(BusinessException.class, action::run).getStatus();
    }

    @Test
    void duplicateScoreEventDoesNotIssueSecondCard() {
        when(cardRepository.existsByApplicationId("A1")).thenReturn(true);

        service.decide(new CreditScoreCalculatedEvent("A1", "customer1", "h", 500, "CALCULATED"));

        verify(cardRepository, never()).save(any());
        verifyNoInteractions(producer);
    }

    @Test
    void goldAndVisaTiersGetTheirLimits() {
        when(cardRepository.existsByApplicationId(any())).thenReturn(false);
        when(cardRepository.existsByCardNumber(any())).thenReturn(false);

        service.decide(new CreditScoreCalculatedEvent("A1", "customer1", "h", 300, "CALCULATED"));
        service.decide(new CreditScoreCalculatedEvent("A2", "customer1", "h", 150, "CALCULATED"));

        org.mockito.ArgumentCaptor<com.zbank.card.event.CardDecisionEvent> captor =
                org.mockito.ArgumentCaptor.forClass(com.zbank.card.event.CardDecisionEvent.class);
        verify(producer, times(2)).publish(captor.capture());
        assertEquals("GOLD", captor.getAllValues().get(0).cardType());
        assertEquals(0, new java.math.BigDecimal("20000").compareTo(captor.getAllValues().get(0).creditLimit()));
        assertEquals("VISA", captor.getAllValues().get(1).cardType());
        assertEquals(0, new java.math.BigDecimal("10000").compareTo(captor.getAllValues().get(1).creditLimit()));
    }

    @Test
    void newPinSameAsFirstTimePinIsRejectedBeforeAnyLookup() {
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "4821", "4821"), "customer1")));
        verifyNoInteractions(cardRepository);
    }

    @Test
    void weakNewPinIsRejected() {
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "1234", "1234"), "customer1")));
        assertEquals(HttpStatus.BAD_REQUEST, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "0000", "0000"), "customer1")));
    }

    @Test
    void unknownCardLooksLikeAnyOtherCredentialFailure() {
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.FORBIDDEN, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7391"), "customer1")));
    }

    @Test
    void wrongDocumentIdFailsAndCountsAsAttempt() {
        Card c = card();
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));

        assertEquals(HttpStatus.FORBIDDEN, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "OTHERDOC9", "7391", "7391"), "customer1")));

        assertEquals(1, c.getFailedAttempts());
        assertFalse(c.isPinChanged());
    }

    @Test
    void blockedCardReturnsLockedEvenWithCorrectDetails() {
        Card c = card();
        c.setStatus(CardStatus.BLOCKED);
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));

        assertEquals(HttpStatus.LOCKED, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7391"), "customer1")));
    }

    @Test
    void secondPinChangeReturnsConflict() {
        Card c = card();
        c.setPinChanged(true);
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));

        assertEquals(HttpStatus.CONFLICT, statusOf(() ->
                service.changePin(new ChangePinRequest(NUMBER, "4821", "DOC12345", "7391", "7391"), "customer1")));
    }

    @Test
    void successfulChangeResetsFailedAttempts() {
        Card c = card();
        c.setFailedAttempts(2);
        when(cardRepository.findByCardNumber(NUMBER)).thenReturn(Optional.of(c));

        service.changePin(new ChangePinRequest(NUMBER, "4821", "doc12345", "7391", "7391"), "customer1");

        assertEquals(0, c.getFailedAttempts());
        assertTrue(c.isPinChanged());
    }

    @Test
    void unknownApplicationCardLookupIs404() {
        when(cardRepository.findByApplicationId("nope")).thenReturn(Optional.empty());
        assertEquals(HttpStatus.NOT_FOUND, statusOf(() -> service.getByApplication("nope", "customer1", false)));
    }
}
