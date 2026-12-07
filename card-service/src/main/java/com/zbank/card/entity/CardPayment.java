package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "card_payment", indexes = @Index(name = "idx_card_payment_card_time", columnList = "card_id, payment_at"))
@Getter @Setter @NoArgsConstructor
public class CardPayment {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "card_id", nullable = false) private Card card;
    @Column(nullable = false, precision = 12, scale = 2) private BigDecimal amount;
    @Column(nullable = false) private LocalDateTime paymentAt;
    @Column(nullable = false, unique = true, length = 36) private String reference;
}
