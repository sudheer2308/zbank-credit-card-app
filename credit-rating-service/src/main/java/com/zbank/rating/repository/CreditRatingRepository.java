package com.zbank.rating.repository;

import com.zbank.rating.entity.CreditRating;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CreditRatingRepository extends JpaRepository<CreditRating, Long> {
    Optional<CreditRating> findByApplicationId(String applicationId);
}
