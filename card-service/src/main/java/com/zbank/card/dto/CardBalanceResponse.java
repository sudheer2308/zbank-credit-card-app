package com.zbank.card.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CardBalanceResponse(String applicationId, String cardNumberMasked, String cardType,
                                 BigDecimal creditLimit, BigDecimal currentBalance, BigDecimal availableCredit,
                                 boolean activated, LocalDateTime activatedAt) { }
