package com.zbank.card.repository;

import com.zbank.card.entity.Card;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CardRepository extends JpaRepository<Card, Long> {
    Optional<Card> findByCardNumber(String cardNumber);
    Optional<Card> findByApplicationId(String applicationId);
    boolean existsByApplicationId(String applicationId);
    boolean existsByCardNumber(String cardNumber);
}
