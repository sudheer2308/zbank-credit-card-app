package com.zbank.card.dto;

import com.zbank.card.entity.Card;
import com.zbank.card.service.CardNumberGenerator;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CardResponse(String applicationId, String cardNumberMasked, String cardType, BigDecimal creditLimit,
                           String status, boolean pinChanged, boolean activated, LocalDateTime activatedAt,
                           BigDecimal currentBalance, BigDecimal availableCredit) {
    public static CardResponse from(Card c, BigDecimal balance) {
        BigDecimal safeBalance = balance == null ? BigDecimal.ZERO : balance;
        return new CardResponse(c.getApplicationId(), CardNumberGenerator.mask(c.getCardNumber()),
                c.getCardType().name(), c.getCreditLimit(), c.getStatus().name(), c.isPinChanged(),
                c.isPinChanged(), c.getActivatedAt(), safeBalance,
                c.getCreditLimit().subtract(safeBalance).max(BigDecimal.ZERO));
    }
}
