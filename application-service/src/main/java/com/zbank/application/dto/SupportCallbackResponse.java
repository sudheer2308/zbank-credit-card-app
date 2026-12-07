package com.zbank.application.dto;

import com.zbank.application.entity.SupportCallback;
import java.time.LocalDateTime;

public record SupportCallbackResponse(Long id, String customerId, String phone, String preferredTime,
                                      String topic, String status, LocalDateTime createdAt) {
    public static SupportCallbackResponse from(SupportCallback request) {
        return new SupportCallbackResponse(request.getId(), request.getCustomerId(), request.getPhone(),
                request.getPreferredTime(), request.getTopic(), request.getStatus(), request.getCreatedAt());
    }
}
