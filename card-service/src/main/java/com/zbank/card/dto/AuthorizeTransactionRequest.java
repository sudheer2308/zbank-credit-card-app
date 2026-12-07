package com.zbank.card.dto;

import com.zbank.card.entity.TransactionChannel;
import com.zbank.card.entity.TransactionRegion;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record AuthorizeTransactionRequest(
        @NotNull TransactionRegion region,
        @NotNull TransactionChannel channel,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 120) String merchantName) { }
