package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "card", uniqueConstraints = {
        @UniqueConstraint(columnNames = "cardNumber"),
        @UniqueConstraint(columnNames = "applicationId")})
@Getter @Setter @NoArgsConstructor
public class Card {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String applicationId;
    private String customerId;
    private String cardNumber;
    private String documentId;
    @Enumerated(EnumType.STRING)
    private CardType cardType;
    private BigDecimal creditLimit;
    private String pinHash;
    private boolean pinChanged;
    private LocalDateTime activatedAt;
    private int failedAttempts;
    @Enumerated(EnumType.STRING)
    private CardStatus status;
    private LocalDateTime createdAt;
}
