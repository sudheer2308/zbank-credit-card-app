package com.zbank.card.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ChangePinRequest(
        @NotBlank @Pattern(regexp = "^\\d{16}$", message = "must be 16 digits") String cardNumber,
        @NotBlank @Pattern(regexp = "^\\d{4}$", message = "must be 4 digits") String firstTimePin,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "must be 6-20 alphanumeric characters") String documentId,
        @NotBlank @Pattern(regexp = "^\\d{4}$", message = "must be 4 digits") String newPin,
        @NotBlank @Pattern(regexp = "^\\d{4}$", message = "must be 4 digits") String confirmPin
) {}
