package com.zbank.card.dto;
import com.zbank.card.entity.FraudReport;
import java.time.LocalDateTime;
public record FraudReportResponse(Long id, Long transactionId, String merchantName, String reason,
                                  String status, LocalDateTime reportedAt, String resolution) {
    public static FraudReportResponse from(FraudReport r) { return new FraudReportResponse(r.getId(), r.getTransaction().getId(),
            r.getTransaction().getMerchantName(), r.getReason(), r.getStatus().name(), r.getReportedAt(), r.getResolution()); }
}
