package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "card_service_request", indexes = @Index(name = "idx_card_request_card_status", columnList = "card_id, status"))
@Getter @Setter @NoArgsConstructor
public class CardServiceRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "card_id", nullable = false) private Card card;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32) private CardServiceRequestType type;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private CardServiceRequestStatus status;
    @Column(nullable = false) private boolean replacementRequested;
    @Column(precision = 12, scale = 2) private BigDecimal requestedLimit;
    @Column(precision = 12, scale = 2) private BigDecimal annualSalary;
    @Column(length = 500) private String message;
    @Column(nullable = false) private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}
