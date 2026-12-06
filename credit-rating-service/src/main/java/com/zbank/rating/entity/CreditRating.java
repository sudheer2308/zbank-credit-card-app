package com.zbank.rating.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "credit_rating", uniqueConstraints = @UniqueConstraint(columnNames = "applicationId"))
@Getter @Setter @NoArgsConstructor
public class CreditRating {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String applicationId;
    private String customerId;
    private String documentId;
    private int score;
    private String source; // PROVIDED or CALCULATED
    private LocalDateTime calculatedAt;
}
