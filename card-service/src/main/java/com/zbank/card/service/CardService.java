package com.zbank.card.service;

import com.zbank.card.config.DemoProperties;
import com.zbank.card.dto.CardResponse;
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
import com.zbank.card.security.DocumentHasher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class CardService {
    static final int MAX_FAILED_ATTEMPTS = 3;
    static final String PIN_GENERATED = "PIN GENERATED";

    private final CardRepository cardRepository;
    private final CardAuditLogRepository auditRepository;
    private final CardEventProducer producer;
    private final PasswordEncoder passwordEncoder;
    private final CardNumberGenerator generator;
    private final DocumentHasher documentHasher;
    private final DemoProperties demo;

    /** Approve / request more documents based on the credit score. */
    @Transactional
    public void decide(CreditScoreCalculatedEvent event) {
        if (cardRepository.existsByApplicationId(event.applicationId())) {
            log.info("Card already issued for application {}, ignoring duplicate event", event.applicationId());
            return;
        }
        CardType.forScore(event.score()).ifPresentOrElse(
                type -> issueCard(event, type),
                () -> producer.publish(new CardDecisionEvent(event.applicationId(), "ADDITIONAL_DOCUMENTS_REQUIRED",
                        event.score(), null, null, null, "Credit score too low, additional documents required")));
    }

    private void issueCard(CreditScoreCalculatedEvent event, CardType type) {
        String number = nextUniqueCardNumber(type);
        String firstPin = generator.generateFirstTimePin();

        Card card = new Card();
        card.setApplicationId(event.applicationId());
        card.setCustomerId(event.customerId());
        card.setDocumentId(event.documentId());
        card.setCardNumber(number);
        card.setCardType(type);
        card.setCreditLimit(type.getCreditLimit());
        card.setPinHash(passwordEncoder.encode(firstPin));
        card.setStatus(CardStatus.ACTIVE);
        card.setCreatedAt(LocalDateTime.now());
        cardRepository.save(card);
        auditRepository.save(new CardAuditLog(CardNumberGenerator.mask(number), "CARD_ISSUED"));

        // Delivering card + PIN to the customer is out of scope. Only logged when card.demo.log-first-pin=true.
        if (demo.logFirstPin()) {
            log.warn("[DEMO ONLY] application={} cardNumber={} firstTimePin={}", event.applicationId(), number, firstPin);
        }

        producer.publish(new CardDecisionEvent(event.applicationId(), "APPROVED", event.score(), type.name(),
                type.getCreditLimit(), CardNumberGenerator.mask(number), "Card approved"));
    }

    private String nextUniqueCardNumber(CardType type) {
        String number;
        do {
            number = generator.generate(type);
        } while (cardRepository.existsByCardNumber(number));
        return number;
    }

    @Transactional(readOnly = true)
    public CardResponse getByApplication(String applicationId, String customerId, boolean admin) {
        return cardRepository.findByApplicationId(applicationId)
                .filter(c -> admin || c.getCustomerId().equals(customerId))
                .map(CardResponse::from)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "No card for application " + applicationId));
    }

    /** First time login: replace the default PIN. noRollbackFor keeps the failed-attempt counter. */
    @Transactional(noRollbackFor = BusinessException.class)
    public ChangePinResponse changePin(ChangePinRequest r, String customerId) {
        if (!r.newPin().equals(r.confirmPin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN and confirm PIN do not match");
        if (r.newPin().equals(r.firstTimePin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN must be different from the first time PIN");
        if (PinPolicy.isWeak(r.newPin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN is too easy to guess");

        Card card = cardRepository.findByCardNumber(r.cardNumber())
                .filter(c -> c.getCustomerId().equals(customerId))   // not the owner: no attempt counted, same error
                .orElseThrow(() -> invalidCredentials());

        if (card.getStatus() == CardStatus.BLOCKED)
            throw new BusinessException(HttpStatus.LOCKED, "Card is blocked after too many failed attempts");
        if (card.isPinChanged())
            throw new BusinessException(HttpStatus.CONFLICT, "PIN has already been changed for this card");

        boolean valid = MessageDigest.isEqual(card.getDocumentId().getBytes(StandardCharsets.UTF_8),
                documentHasher.hash(r.documentId()).getBytes(StandardCharsets.UTF_8))
                && passwordEncoder.matches(r.firstTimePin(), card.getPinHash());
        if (!valid) {
            card.setFailedAttempts(card.getFailedAttempts() + 1);
            if (card.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) card.setStatus(CardStatus.BLOCKED);
            cardRepository.save(card);
            throw invalidCredentials();
        }

        card.setPinHash(passwordEncoder.encode(r.newPin()));
        card.setPinChanged(true);
        card.setFailedAttempts(0);
        cardRepository.save(card);

        String masked = CardNumberGenerator.mask(card.getCardNumber());
        auditRepository.save(new CardAuditLog(masked, PIN_GENERATED));
        return new ChangePinResponse(masked, PIN_GENERATED, "PIN updated successfully");
    }

    private BusinessException invalidCredentials() {
        return new BusinessException(HttpStatus.FORBIDDEN, "Invalid card details");
    }
}
