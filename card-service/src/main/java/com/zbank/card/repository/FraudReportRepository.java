package com.zbank.card.repository;

import com.zbank.card.entity.FraudReport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FraudReportRepository extends JpaRepository<FraudReport, Long> {
    boolean existsByTransaction_Id(Long transactionId);
    List<FraudReport> findAllByOrderByReportedAtDesc();
    List<FraudReport> findByCard_CustomerIdOrderByReportedAtDesc(String customerId);
}
