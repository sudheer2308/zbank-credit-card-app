package com.zbank.card.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ReportFraudRequest(@NotBlank @Size(max = 500) String reason) { }
