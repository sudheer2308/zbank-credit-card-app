package com.zbank.card.service;

import com.zbank.card.config.DemoProperties;
import com.zbank.card.dto.*;
import com.zbank.card.entity.*;
import com.zbank.card.event.CardDecisionEvent;
import com.zbank.card.event.CreditScoreCalculatedEvent;
import com.zbank.card.exception.BusinessException;
import com.zbank.card.kafka.CardEventProducer;
import com.zbank.card.repository.CardAuditLogRepository;
import com.zbank.card.repository.CardRepository;
import com.zbank.card.repository.CardTransactionControlRepository;
import com.zbank.card.repository.CardTransactionRepository;
import com.zbank.card.security.DocumentHasher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CardService {
    static final int MAX_FAILED_ATTEMPTS = 3;
    static final String PIN_GENERATED = "PIN GENERATED";
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);

    private final CardRepository cardRepository;
    private final CardAuditLogRepository auditRepository;
    private final CardEventProducer producer;
    private final PasswordEncoder passwordEncoder;
    private final CardNumberGenerator generator;
    private final DocumentHasher documentHasher;
    private final DemoProperties demo;
    private final CardTransactionControlRepository controlRepository;
    private final CardTransactionRepository transactionRepository;
    private final StatementExporter statementExporter;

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
        Card persisted = cardRepository.save(card);
        if (persisted == null) persisted = card; // supports repository mocks; JPA returns the persisted entity
        createDefaultControls(persisted);
        auditRepository.save(new CardAuditLog(CardNumberGenerator.mask(number), "CARD_ISSUED"));

        if (demo.logFirstPin()) {
            log.warn("[DEMO ONLY] application={} cardNumber={} firstTimePin={}", event.applicationId(), number, firstPin);
        }
        producer.publish(new CardDecisionEvent(event.applicationId(), "APPROVED", event.score(), type.name(),
                type.getCreditLimit(), CardNumberGenerator.mask(number), "Card approved"));
    }

    private void createDefaultControls(Card card) {
        List<CardTransactionControl> defaults = new ArrayList<>();
        for (TransactionRegion region : TransactionRegion.values()) {
            for (TransactionChannel channel : TransactionChannel.values()) {
                CardTransactionControl control = new CardTransactionControl();
                control.setCard(card);
                control.setRegion(region);
                control.setChannel(channel);
                control.setEnabled(region == TransactionRegion.DOMESTIC);
                control.setPerTransactionLimit(card.getCreditLimit());
                defaults.add(control);
            }
        }
        controlRepository.saveAll(defaults);
    }

    private String nextUniqueCardNumber(CardType type) {
        String number;
        do { number = generator.generate(type); } while (cardRepository.existsByCardNumber(number));
        return number;
    }

    @Transactional(readOnly = true)
    public CardResponse getByApplication(String applicationId, String customerId, boolean admin) {
        Card card = cardRepository.findByApplicationId(applicationId)
                .filter(c -> admin || c.getCustomerId().equals(customerId))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "No card for application " + applicationId));
        return CardResponse.from(card, balance(card));
    }

    /** First time login: replacing the default PIN activates the card. */
    @Transactional(noRollbackFor = BusinessException.class)
    public ChangePinResponse changePin(ChangePinRequest r, String customerId) {
        if (!r.newPin().equals(r.confirmPin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN and confirm PIN do not match");
        if (r.newPin().equals(r.firstTimePin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN must be different from the first time PIN");
        if (PinPolicy.isWeak(r.newPin()))
            throw new BusinessException(HttpStatus.BAD_REQUEST, "New PIN is too easy to guess");

        Card card = cardRepository.findByCardNumber(r.cardNumber())
                .filter(c -> c.getCustomerId().equals(customerId))
                .orElseThrow(this::invalidCredentials);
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
        card.setActivatedAt(LocalDateTime.now());
        card.setFailedAttempts(0);
        cardRepository.save(card);
        auditRepository.save(new CardAuditLog(CardNumberGenerator.mask(card.getCardNumber()), PIN_GENERATED));
        return new ChangePinResponse(CardNumberGenerator.mask(card.getCardNumber()), PIN_GENERATED,
                "PIN updated successfully; card activated", card.getApplicationId());
    }

    @Transactional
    public List<TransactionControlResponse> getControls(String applicationId, String customerId) {
        Card card = ownedCard(applicationId, customerId);
        requireActivated(card);
        return ensureControls(card).stream().map(TransactionControlResponse::from).toList();
    }

    @Transactional
    public List<TransactionControlResponse> updateControls(String applicationId, String customerId,
                                                            UpdateTransactionControlsRequest request) {
        Card card = lockOwnedCard(applicationId, customerId);
        requireActivated(card);
        List<TransactionControlUpdate> updates = request.controls();
        Set<String> keys = updates.stream().map(u -> key(u.region(), u.channel())).collect(Collectors.toSet());
        if (keys.size() != 8 || updates.size() != 8)
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Provide exactly one control for each region and transaction type");
        for (TransactionControlUpdate update : updates) {
            if (update.perTransactionLimit().compareTo(card.getCreditLimit()) > 0)
                throw new BusinessException(HttpStatus.BAD_REQUEST, "A per-transaction limit cannot exceed the card credit limit");
        }
        Map<String, CardTransactionControl> controls = ensureControls(card).stream()
                .collect(Collectors.toMap(c -> key(c.getRegion(), c.getChannel()), c -> c));
        for (TransactionControlUpdate update : updates) {
            CardTransactionControl control = controls.get(key(update.region(), update.channel()));
            control.setEnabled(update.enabled());
            control.setPerTransactionLimit(update.perTransactionLimit());
        }
        return controlRepository.saveAll(new ArrayList<>(controls.values())).stream()
                .sorted(Comparator.comparing(CardTransactionControl::getRegion).thenComparing(CardTransactionControl::getChannel))
                .map(TransactionControlResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public CardBalanceResponse getBalance(String applicationId, String customerId) {
        Card card = ownedCard(applicationId, customerId);
        requireActivated(card);
        BigDecimal current = balance(card);
        return new CardBalanceResponse(applicationId, CardNumberGenerator.mask(card.getCardNumber()), card.getCardType().name(),
                card.getCreditLimit(), current, card.getCreditLimit().subtract(current).max(BigDecimal.ZERO),
                true, card.getActivatedAt());
    }

    @Transactional(readOnly = true)
    public List<TransactionResponse> getTransactions(String applicationId, String customerId) {
        Card card = ownedCard(applicationId, customerId);
        requireActivated(card);
        return transactionRepository.findByCard_IdOrderByTransactionAtDesc(card.getId()).stream()
                .map(TransactionResponse::from).toList();
    }

    @Transactional
    public TransactionResponse authorizeTransaction(String applicationId, String customerId, AuthorizeTransactionRequest request) {
        Card card = lockOwnedCard(applicationId, customerId);
        requireActivated(card);
        if (card.getStatus() != CardStatus.ACTIVE)
            throw new BusinessException(HttpStatus.LOCKED, "This card is blocked");
        ensureControls(card); // upgrades cards issued before transaction controls were introduced
        CardTransactionControl control = controlRepository.findByCard_IdAndRegionAndChannel(card.getId(), request.region(), request.channel())
                .orElseThrow(() -> new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "No transaction control is configured for this type"));
        if (!control.isEnabled())
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "This transaction type is disabled for the selected region");
        if (request.amount().compareTo(control.getPerTransactionLimit()) > 0)
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Amount exceeds the per-transaction limit for this type");
        BigDecimal current = balance(card);
        if (current.add(request.amount()).compareTo(card.getCreditLimit()) > 0)
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Transaction would exceed available credit");

        CardTransaction transaction = new CardTransaction();
        transaction.setCard(card);
        transaction.setRegion(request.region());
        transaction.setChannel(request.channel());
        transaction.setAmount(request.amount());
        transaction.setMerchantName(request.merchantName().trim());
        transaction.setTransactionAt(LocalDateTime.now());
        transaction = transactionRepository.save(transaction);
        auditRepository.save(new CardAuditLog(CardNumberGenerator.mask(card.getCardNumber()), "TRANSACTION_APPROVED"));
        return TransactionResponse.from(transaction);
    }

    @Transactional(readOnly = true)
    public byte[] statementPdf(String applicationId, String customerId) {
        Card card = ownedCard(applicationId, customerId);
        requireActivated(card);
        return statementExporter.pdf(card, balance(card), transactionRepository.findByCard_IdOrderByTransactionAtDesc(card.getId()));
    }

    @Transactional(readOnly = true)
    public byte[] statementExcel(String applicationId, String customerId) {
        Card card = ownedCard(applicationId, customerId);
        requireActivated(card);
        return statementExporter.excel(card, balance(card), transactionRepository.findByCard_IdOrderByTransactionAtDesc(card.getId()));
    }

    private List<CardTransactionControl> ensureControls(Card card) {
        List<CardTransactionControl> existing = controlRepository.findByCard_IdOrderByRegionAscChannelAsc(card.getId());
        Set<String> present = existing.stream().map(c -> key(c.getRegion(), c.getChannel())).collect(Collectors.toSet());
        List<CardTransactionControl> missing = new ArrayList<>();
        for (TransactionRegion region : TransactionRegion.values()) {
            for (TransactionChannel channel : TransactionChannel.values()) {
                if (!present.contains(key(region, channel))) {
                    CardTransactionControl control = new CardTransactionControl();
                    control.setCard(card); control.setRegion(region); control.setChannel(channel);
                    control.setEnabled(region == TransactionRegion.DOMESTIC);
                    control.setPerTransactionLimit(card.getCreditLimit());
                    missing.add(control);
                }
            }
        }
        if (!missing.isEmpty()) {
            controlRepository.saveAll(missing);
            existing = controlRepository.findByCard_IdOrderByRegionAscChannelAsc(card.getId());
        }
        return existing;
    }

    private String key(TransactionRegion region, TransactionChannel channel) { return region.name() + ":" + channel.name(); }
    private Card ownedCard(String applicationId, String customerId) {
        return cardRepository.findByApplicationId(applicationId).filter(c -> c.getCustomerId().equals(customerId))
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Card not found"));
    }
    private Card lockOwnedCard(String applicationId, String customerId) {
        return cardRepository.lockOwnedCard(applicationId, customerId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Card not found"));
    }
    private void requireActivated(Card card) {
        if (!card.isPinChanged()) throw new BusinessException(HttpStatus.CONFLICT, "Activate your card by changing its first-time PIN first");
    }
    private BigDecimal balance(Card card) {
        if (card.getId() == null) return ZERO;
        BigDecimal value = transactionRepository.sumAmountByCardId(card.getId());
        return value == null ? ZERO : value;
    }
    private BusinessException invalidCredentials() { return new BusinessException(HttpStatus.FORBIDDEN, "Invalid card details"); }
}
