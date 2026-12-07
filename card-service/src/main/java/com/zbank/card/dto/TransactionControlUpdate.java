package com.zbank.card.dto;

import com.zbank.card.entity.TransactionChannel;
import com.zbank.card.entity.TransactionRegion;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TransactionControlUpdate(
        @NotNull TransactionRegion region,
        @NotNull TransactionChannel channel,
        boolean enabled,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal perTransactionLimit) { }
