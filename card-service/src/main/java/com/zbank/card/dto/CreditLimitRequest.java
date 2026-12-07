package com.zbank.card.dto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
public record CreditLimitRequest(@NotNull @DecimalMin("0.01") BigDecimal requestedLimit,
                                 @NotNull @DecimalMin("0.01") BigDecimal annualSalary,
                                 @Size(max = 500) String message) { }
