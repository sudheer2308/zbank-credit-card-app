package com.zbank.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SupportCallbackRequest(
        @NotBlank @Pattern(regexp = "[+0-9() .-]{7,24}") String phone,
        @NotBlank @Size(max = 100) String preferredTime,
        @NotBlank @Size(max = 500) String topic) {}
