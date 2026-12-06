package com.zbank.card.dto;

import com.zbank.card.entity.Card;
import com.zbank.card.service.CardNumberGenerator;

import java.math.BigDecimal;

public record CardResponse(String applicationId, String cardNumberMasked, String cardType, BigDecimal creditLimit,
                           String status, boolean pinChanged) {
    public static CardResponse from(Card c) {
        return new CardResponse(c.getApplicationId(), CardNumberGenerator.mask(c.getCardNumber()),
                c.getCardType().name(), c.getCreditLimit(), c.getStatus().name(), c.isPinChanged());
    }
}
