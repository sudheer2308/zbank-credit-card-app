package com.zbank.application.repository;

import com.zbank.application.entity.SupportCallback;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportCallbackRepository extends JpaRepository<SupportCallback, Long> {
    List<SupportCallback> findAllByOrderByCreatedAtDesc();
}
