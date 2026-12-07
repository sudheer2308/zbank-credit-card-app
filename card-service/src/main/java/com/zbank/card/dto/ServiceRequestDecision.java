package com.zbank.card.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ServiceRequestDecision(@NotBlank String decision, @Size(max = 500) String message) { }
