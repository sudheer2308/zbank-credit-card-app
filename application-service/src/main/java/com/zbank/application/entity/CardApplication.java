package com.zbank.application.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "card_application", indexes = @Index(name = "idx_doc", columnList = "documentType,documentNumberHash"))
@Getter @Setter @NoArgsConstructor
public class CardApplication {
    @Id
    private String id;
    private String customerId;          // JWT subject of the owner

    // basic user information
    private String firstName;
    private String lastName;
    private LocalDate dateOfBirth;
    private String email;
    private String phone;

    // employment information
    @Enumerated(EnumType.STRING)
    private EmploymentType employmentType;
    private String employerName;
    @Column(precision = 14, scale = 2)
    private BigDecimal annualSalary;
    private int existingCardsCount;
    private Integer existingCreditScore;

    // identity document
    @Enumerated(EnumType.STRING)
    private DocumentType documentType;
    private String documentNumberEnc;   // AES-GCM encrypted
    private String documentNumberHash;  // HMAC for lookups / events

    // outcome (filled asynchronously by events)
    private Integer creditScore;
    @Enumerated(EnumType.STRING)
    private ApplicationStatus status;
    private String cardType;
    private BigDecimal creditLimit;
    private String cardNumberMasked;
    private String remarks;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String sagaState; // SUBMITTED -> CREDIT_CHECKED -> decision
}
