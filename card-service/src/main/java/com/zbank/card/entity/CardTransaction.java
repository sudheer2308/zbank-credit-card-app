package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "card_transaction", indexes = @Index(name = "idx_card_tx_card_time", columnList = "card_id, transaction_at"))
@Getter @Setter @NoArgsConstructor
public class CardTransaction {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private Card card;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private TransactionRegion region;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private TransactionChannel channel;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false, length = 120)
    private String merchantName;
    @Column(nullable = false)
    private LocalDateTime transactionAt;
}
