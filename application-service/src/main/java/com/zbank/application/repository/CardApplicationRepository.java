package com.zbank.application.repository;

import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.entity.CardApplication;
import com.zbank.application.entity.DocumentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;

public interface CardApplicationRepository extends JpaRepository<CardApplication, String> {
    boolean existsByDocumentTypeAndDocumentNumberHashAndStatusIn(DocumentType type, String number, Collection<ApplicationStatus> statuses);

    java.util.List<CardApplication> findByCustomerIdOrderByCreatedAtDesc(String customerId);

    java.util.List<CardApplication> findAllByOrderByCreatedAtDesc();
}
