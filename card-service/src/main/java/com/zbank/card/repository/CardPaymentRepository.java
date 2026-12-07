package com.zbank.card.repository;

import com.zbank.card.entity.CardPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;

public interface CardPaymentRepository extends JpaRepository<CardPayment, Long> {
    List<CardPayment> findByCard_IdOrderByPaymentAtDesc(Long cardId);
    @Query("select coalesce(sum(p.amount), 0) from CardPayment p where p.card.id = :cardId")
    BigDecimal sumAmountByCardId(@Param("cardId") Long cardId);
}
