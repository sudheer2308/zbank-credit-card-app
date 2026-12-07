package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "card_transaction_control", uniqueConstraints = @UniqueConstraint(
        name = "uk_card_control_region_channel", columnNames = {"card_id", "region", "channel"}))
@Getter @Setter @NoArgsConstructor
public class CardTransactionControl {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "card_id", nullable = false)
    private Card card;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private TransactionRegion region;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private TransactionChannel channel;
    @Column(nullable = false)
    private boolean enabled;
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal perTransactionLimit;
}
