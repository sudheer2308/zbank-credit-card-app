package com.zbank.card.dto;

import com.zbank.card.entity.CardTransactionControl;
import java.math.BigDecimal;

public record TransactionControlResponse(String region, String channel, boolean enabled, BigDecimal perTransactionLimit) {
    public static TransactionControlResponse from(CardTransactionControl c) {
        return new TransactionControlResponse(c.getRegion().name(), c.getChannel().name(), c.isEnabled(), c.getPerTransactionLimit());
    }
}
