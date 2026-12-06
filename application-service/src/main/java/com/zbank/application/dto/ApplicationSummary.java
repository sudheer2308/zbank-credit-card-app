package com.zbank.application.dto;

import com.zbank.application.entity.CardApplication;
import java.time.LocalDateTime;

public record ApplicationSummary(String applicationId, String firstName, String lastName,
                                 LocalDateTime createdAt, String status, String sagaState, boolean editable) {
    public static ApplicationSummary from(CardApplication application) {
        return new ApplicationSummary(application.getId(), application.getFirstName(),
                application.getLastName(), application.getCreatedAt(),
                application.getStatus().name(), application.getSagaState(), true);
    }
}
