package com.zbank.card.repository;

import com.zbank.card.entity.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface CardServiceRequestRepository extends JpaRepository<CardServiceRequest, Long> {
    List<CardServiceRequest> findAllByOrderByCreatedAtDesc();
    List<CardServiceRequest> findByCard_CustomerIdOrderByCreatedAtDesc(String customerId);
    boolean existsByCard_IdAndTypeAndStatus(Long cardId, CardServiceRequestType type, CardServiceRequestStatus status);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from CardServiceRequest r join fetch r.card where r.id = :id")
    Optional<CardServiceRequest> findByIdForUpdate(@Param("id") Long id);
}
