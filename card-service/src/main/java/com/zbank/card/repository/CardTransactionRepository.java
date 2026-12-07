package com.zbank.card.repository;

import com.zbank.card.entity.CardTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CardTransactionRepository extends JpaRepository<CardTransaction, Long> {
    List<CardTransaction> findByCard_IdOrderByTransactionAtDesc(Long cardId);
    Optional<CardTransaction> findByIdAndCard_Id(Long id, Long cardId);
    @Query("select coalesce(sum(t.amount), 0) from CardTransaction t where t.card.id = :cardId")
    BigDecimal sumAmountByCardId(@Param("cardId") Long cardId);
}
