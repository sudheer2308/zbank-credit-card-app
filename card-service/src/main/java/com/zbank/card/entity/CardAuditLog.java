package com.zbank.card.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "card_audit_log")
@Getter @Setter @NoArgsConstructor
public class CardAuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String cardNumberMasked;
    private String event;
    private LocalDateTime createdAt;

    public CardAuditLog(String cardNumberMasked, String event) {
        this.cardNumberMasked = cardNumberMasked;
        this.event = event;
        this.createdAt = LocalDateTime.now();
    }
}
