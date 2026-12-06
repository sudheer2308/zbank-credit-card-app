package com.zbank.application.dto;

import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.entity.CardApplication;

import java.math.BigDecimal;

public record ApplicationResponse(String applicationId, ApplicationStatus status, Integer creditScore,
                                  String cardType, BigDecimal creditLimit, String cardNumberMasked, String remarks) {
    public static ApplicationResponse from(CardApplication a) {
        return new ApplicationResponse(a.getId(), a.getStatus(), a.getCreditScore(), a.getCardType(),
                a.getCreditLimit(), a.getCardNumberMasked(), a.getRemarks());
    }
}
