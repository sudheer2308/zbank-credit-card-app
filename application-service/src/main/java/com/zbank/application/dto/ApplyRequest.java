package com.zbank.application.dto;

import com.zbank.application.entity.DocumentType;
import com.zbank.application.entity.EmploymentType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ApplyRequest(
        @NotBlank @Size(max = 50) @Pattern(regexp = "^[A-Za-z .'-]+$", message = "must contain only letters") String firstName,
        @NotBlank @Size(max = 50) @Pattern(regexp = "^[A-Za-z .'-]+$", message = "must contain only letters") String lastName,
        @NotNull @Past LocalDate dateOfBirth,
        @NotBlank @Email String email,
        @NotBlank @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "must be 10-15 digits, optional leading +") String phone,
        @NotNull EmploymentType employmentType,
        @NotBlank @Size(max = 100) String employerName,
        @NotNull @DecimalMin("0.0") @Digits(integer = 12, fraction = 2) BigDecimal annualSalary,
        @Min(0) @Max(20) Integer existingCardsCount,
        @Min(0) @Max(1000) Integer existingCreditScore,
        @NotNull DocumentType documentType,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9]{6,20}$", message = "must be 6-20 alphanumeric characters") String documentNumber
) {}
