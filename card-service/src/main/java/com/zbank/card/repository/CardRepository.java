package com.zbank.card.repository;

import com.zbank.card.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {
    Optional<Card> findByCardNumber(String cardNumber);
    Optional<Card> findByApplicationId(String applicationId);
    boolean existsByApplicationId(String applicationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Card c where c.applicationId = :applicationId and c.customerId = :customerId")
    Optional<Card> lockOwnedCard(@Param("applicationId") String applicationId, @Param("customerId") String customerId);
    boolean existsByCardNumber(String cardNumber);
}
