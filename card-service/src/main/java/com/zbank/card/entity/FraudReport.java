package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDateTime;

@Entity
@Table(name = "fraud_report", uniqueConstraints = @UniqueConstraint(name = "uk_fraud_report_transaction", columnNames = "transaction_id"))
@Getter @Setter @NoArgsConstructor
public class FraudReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "card_id", nullable = false) private Card card;
    @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "transaction_id", nullable = false) private CardTransaction transaction;
    @Column(nullable = false, length = 500) private String reason;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private FraudReportStatus status;
    @Column(nullable = false) private LocalDateTime reportedAt;
    private LocalDateTime resolvedAt;
    @Column(length = 500) private String resolution;
}
