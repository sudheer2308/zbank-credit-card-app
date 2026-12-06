package com.zbank.application.event;

import java.math.BigDecimal;

public record CardDecisionEvent(String applicationId, String decision, int creditScore, String cardType,
                                BigDecimal creditLimit, String cardNumberMasked, String reason) {}
