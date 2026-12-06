package com.zbank.rating.event;

import java.math.BigDecimal;

public record ApplicationSubmittedEvent(String applicationId, String customerId, String documentId,
                                        BigDecimal annualSalary, int existingCardsCount, Integer existingCreditScore) {}
