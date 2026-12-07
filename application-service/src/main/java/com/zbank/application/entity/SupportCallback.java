package com.zbank.application.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "support_callback")
@Getter @Setter @NoArgsConstructor
public class SupportCallback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String customerId;
    private String phone;
    private String preferredTime;
    private String topic;
    private String status;
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (status == null) status = "OPEN";
        if (createdAt == null) createdAt = LocalDateTime.now();
    }
}
