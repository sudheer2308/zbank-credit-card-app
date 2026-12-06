package com.zbank.card.repository;

import com.zbank.card.entity.CardAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CardAuditLogRepository extends JpaRepository<CardAuditLog, Long> {
    List<CardAuditLog> findByCardNumberMaskedOrderByIdAsc(String cardNumberMasked);
}
