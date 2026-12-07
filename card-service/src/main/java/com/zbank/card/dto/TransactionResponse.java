package com.zbank.card.dto;

import com.zbank.card.entity.CardTransaction;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionResponse(Long id, String region, String channel, BigDecimal amount,
                                  String merchantName, LocalDateTime transactionAt) {
    public static TransactionResponse from(CardTransaction t) {
        return new TransactionResponse(t.getId(), t.getRegion().name(), t.getChannel().name(),
                t.getAmount(), t.getMerchantName(), t.getTransactionAt());
    }
}
