package com.zbank.application.service;

import com.zbank.application.dto.ApplicationResponse;
import com.zbank.application.dto.ApplyRequest;
import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.entity.CardApplication;
import com.zbank.application.event.ApplicationSubmittedEvent;
import com.zbank.application.event.CardDecisionEvent;
import com.zbank.application.event.CreditScoreCalculatedEvent;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.kafka.ApplicationEventProducer;
import com.zbank.application.repository.CardApplicationRepository;
import com.zbank.application.security.DocumentHasher;
import com.zbank.application.security.FieldEncryptor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApplicationService {
    static final int MINIMUM_AGE = 18;

    private final CardApplicationRepository repository;
    private final ApplicationEventProducer producer;
    private final FieldEncryptor encryptor;
    private final DocumentHasher hasher;

    @Transactional
    public ApplicationResponse apply(ApplyRequest request, String customerId) {
        validateBusinessRules(request);

        CardApplication app = toEntity(request, customerId);
        app.setSagaState("SUBMITTED");
        repository.save(app);

        producer.publishSubmitted(new ApplicationSubmittedEvent(
                app.getId(),
                app.getCustomerId(),
                app.getDocumentNumberHash(),
                app.getAnnualSalary(),
                app.getExistingCardsCount(),
                app.getExistingCreditScore()));
        return ApplicationResponse.from(app);
    }

    @Transactional(readOnly = true)
    public ApplicationResponse get(String id, String customerId, boolean admin) {
        return repository.findById(id)
                .filter(a -> admin || a.getCustomerId().equals(customerId))   // 404 (not 403) so IDs can't be probed
                .map(ApplicationResponse::from)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<com.zbank.application.dto.ApplicationSummary> list(String customerId, boolean admin) {
        List<CardApplication> applications = admin
                ? repository.findAllByOrderByCreatedAtDesc()
                : repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
        return applications.stream()
                .map(com.zbank.application.dto.ApplicationSummary::from)
                .collect(java.util.stream.Collectors.toList());
    }

    @Transactional(readOnly = true)
    public com.zbank.application.dto.ApplicationEditData getEditable(String id, boolean admin) {
        requireAdmin(admin);
        CardApplication application = repository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        return com.zbank.application.dto.ApplicationEditData.from(application, encryptor);
    }

    @Transactional
    public ApplicationResponse edit(String id, ApplyRequest request, boolean admin) {
        requireAdmin(admin);
        validateApplicantAge(request);
        CardApplication application = repository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        boolean underwritingLocked = application.getCreditScore() != null
                || application.getStatus() != ApplicationStatus.SUBMITTED;
        String newDocumentHash = hasher.hash(request.documentNumber());
        if (underwritingLocked) {
            boolean changed = !request.dateOfBirth().equals(application.getDateOfBirth())
                    || request.employmentType() != application.getEmploymentType()
                    || !request.employerName().trim().equals(application.getEmployerName())
                    || request.annualSalary().compareTo(application.getAnnualSalary()) != 0
                    || Optional.ofNullable(request.existingCardsCount()).orElse(0) != application.getExistingCardsCount()
                    || !Optional.ofNullable(request.existingCreditScore()).equals(Optional.ofNullable(application.getExistingCreditScore()))
                    || request.documentType() != application.getDocumentType()
                    || !newDocumentHash.equals(application.getDocumentNumberHash());
            if (changed) {
                throw new BusinessException(HttpStatus.CONFLICT,
                        "Underwriting fields are locked after review begins; only name, email and phone can be corrected");
            }
        } else if ((!newDocumentHash.equals(application.getDocumentNumberHash())
                || request.documentType() != application.getDocumentType())
                && repository.existsByDocumentTypeAndDocumentNumberHashAndStatusIn(
                        request.documentType(), newDocumentHash,
                        List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.APPROVED))) {
            throw new BusinessException(HttpStatus.CONFLICT, "An active application already exists for this identity document");
        }

        application.setFirstName(request.firstName().trim());
        application.setLastName(request.lastName().trim());
        application.setEmail(request.email().trim().toLowerCase());
        application.setPhone(request.phone().trim());
        if (!underwritingLocked) {
            application.setDateOfBirth(request.dateOfBirth());
            application.setEmploymentType(request.employmentType());
            application.setEmployerName(request.employerName().trim());
            application.setAnnualSalary(request.annualSalary());
            application.setExistingCardsCount(Optional.ofNullable(request.existingCardsCount()).orElse(0));
            application.setExistingCreditScore(request.existingCreditScore());
            application.setDocumentType(request.documentType());
            application.setDocumentNumberEnc(encryptor.encrypt(request.documentNumber().trim().toUpperCase()));
            application.setDocumentNumberHash(newDocumentHash);
            application.setCreditScore(null);
            application.setSagaState("SUBMITTED");
        }
        application.setUpdatedAt(LocalDateTime.now());
        repository.save(application);
        if (!underwritingLocked) {
            producer.publishSubmitted(new ApplicationSubmittedEvent(
                    application.getId(), application.getCustomerId(), application.getDocumentNumberHash(),
                    application.getAnnualSalary(), application.getExistingCardsCount(), application.getExistingCreditScore()));
        }
        return ApplicationResponse.from(application);
    }

    @Transactional
    public void reject(String id, String message, boolean admin) {
        requireAdmin(admin);
        CardApplication application = repository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Application not found"));
        if (application.getStatus() != ApplicationStatus.SUBMITTED) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only applications awaiting review can be rejected");
        }
        application.setStatus(ApplicationStatus.REJECTED);
        application.setSagaState("REJECTED");
        application.setRemarks(message.trim());
        application.setUpdatedAt(LocalDateTime.now());
        repository.save(application);
    }

    private void requireAdmin(boolean admin) {
        if (!admin) throw new BusinessException(HttpStatus.FORBIDDEN, "Administrator role required");
    }

    private void validateApplicantAge(ApplyRequest request) {
        if (Period.between(request.dateOfBirth(), LocalDate.now()).getYears() < MINIMUM_AGE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Applicant must be at least " + MINIMUM_AGE + " years old");
        }
    }

    @Transactional
    public void applyCreditScore(CreditScoreCalculatedEvent event) {
        update(event.applicationId(), a -> { a.setCreditScore(event.score()); a.setSagaState("CREDIT_CHECKED"); });
    }

    @Transactional
    public void applyDecision(CardDecisionEvent event) {
        update(event.applicationId(), a -> {
            a.setCreditScore(event.creditScore());
            a.setStatus(ApplicationStatus.valueOf(event.decision()));
            a.setSagaState(event.decision());
            a.setCardType(event.cardType());
            a.setCreditLimit(event.creditLimit());
            a.setCardNumberMasked(event.cardNumberMasked());
            a.setRemarks(event.reason());
        });
    }

    private void update(String applicationId, Consumer<CardApplication> mutation) {
        Optional<CardApplication> found = repository.findById(applicationId);
        found.ifPresentOrElse(a -> {
            if (a.getStatus() != ApplicationStatus.SUBMITTED) {
                log.info("Ignoring late event for decided application {}", applicationId);
                return;
            }
            mutation.accept(a);
            a.setUpdatedAt(LocalDateTime.now());
            repository.save(a);
        }, () -> log.warn("Event for unknown application {}", applicationId));
    }

    void validateBusinessRules(ApplyRequest r) {
        if (Period.between(r.dateOfBirth(), LocalDate.now()).getYears() < MINIMUM_AGE) {
            throw new BusinessException(HttpStatus.UNPROCESSABLE_ENTITY, "Applicant must be at least " + MINIMUM_AGE + " years old");
        }
        boolean activeExists = repository.existsByDocumentTypeAndDocumentNumberHashAndStatusIn(
                r.documentType(), hasher.hash(r.documentNumber()), List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.APPROVED));
        if (activeExists) {
            throw new BusinessException(HttpStatus.CONFLICT, "An active application already exists for this identity document");
        }
    }

    private CardApplication toEntity(ApplyRequest r, String customerId) {
        CardApplication a = new CardApplication();
        a.setId(UUID.randomUUID().toString());
        a.setCustomerId(customerId);
        a.setFirstName(r.firstName().trim());
        a.setLastName(r.lastName().trim());
        a.setDateOfBirth(r.dateOfBirth());
        a.setEmail(r.email().toLowerCase());
        a.setPhone(r.phone());
        a.setEmploymentType(r.employmentType());
        a.setEmployerName(r.employerName().trim());
        a.setAnnualSalary(r.annualSalary());
        a.setExistingCardsCount(Optional.ofNullable(r.existingCardsCount()).orElse(0));
        a.setExistingCreditScore(r.existingCreditScore());
        a.setDocumentType(r.documentType());
        a.setDocumentNumberEnc(encryptor.encrypt(r.documentNumber().toUpperCase()));
        a.setDocumentNumberHash(hasher.hash(r.documentNumber()));
        a.setStatus(ApplicationStatus.SUBMITTED);
        a.setCreatedAt(LocalDateTime.now());
        a.setUpdatedAt(a.getCreatedAt());
        return a;
    }


    @Transactional
    public void delete(String id, String username, boolean admin) {
        CardApplication application = repository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        HttpStatus.NOT_FOUND, "Application not found"));

        requireAdmin(admin);
        repository.delete(application);
    }
}
