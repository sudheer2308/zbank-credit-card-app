package com.zbank.application.event;

import java.math.BigDecimal;

/** documentId is the HMAC of the identity document number, never the raw value. */
public record ApplicationSubmittedEvent(String applicationId, String customerId, String documentId,
                                        BigDecimal annualSalary, int existingCardsCount, Integer existingCreditScore) {}
