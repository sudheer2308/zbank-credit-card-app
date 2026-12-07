package com.zbank.card.dto;
import com.zbank.card.entity.CardServiceRequest;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public record ServiceRequestResponse(Long id, String applicationId, String cardNumberMasked, String type,
        String status, boolean replacementRequested, BigDecimal requestedLimit, BigDecimal annualSalary,
        String message, LocalDateTime createdAt, LocalDateTime reviewedAt) {
    public static ServiceRequestResponse from(CardServiceRequest r) {
        return new ServiceRequestResponse(r.getId(), r.getCard().getApplicationId(),
                com.zbank.card.service.CardNumberGenerator.mask(r.getCard().getCardNumber()), r.getType().name(),
                r.getStatus().name(), r.isReplacementRequested(), r.getRequestedLimit(), r.getAnnualSalary(),
                r.getMessage(), r.getCreatedAt(), r.getReviewedAt());
    }
}
