package com.zbank.card.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ResolveFraudRequest(@NotBlank @Size(max = 500) String resolution) { }
