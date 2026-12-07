package com.zbank.card.repository;

import com.zbank.card.entity.CardTransactionControl;
import com.zbank.card.entity.TransactionChannel;
import com.zbank.card.entity.TransactionRegion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CardTransactionControlRepository extends JpaRepository<CardTransactionControl, Long> {
    List<CardTransactionControl> findByCard_IdOrderByRegionAscChannelAsc(Long cardId);
    Optional<CardTransactionControl> findByCard_IdAndRegionAndChannel(Long cardId, TransactionRegion region, TransactionChannel channel);
}
