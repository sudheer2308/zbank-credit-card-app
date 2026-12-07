package com.zbank.card.dto;
import com.zbank.card.entity.CardPayment;
import java.math.BigDecimal;
import java.time.LocalDateTime;
public record PaymentResponse(Long id, BigDecimal amount, LocalDateTime paymentAt, String reference) {
    public static PaymentResponse from(CardPayment p) { return new PaymentResponse(p.getId(), p.getAmount(), p.getPaymentAt(), p.getReference()); }
}
