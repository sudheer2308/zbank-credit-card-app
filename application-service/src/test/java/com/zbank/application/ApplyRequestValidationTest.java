package com.zbank.application;

import com.zbank.application.dto.ApplyRequest;
import com.zbank.application.entity.DocumentType;
import com.zbank.application.entity.EmploymentType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplyRequestValidationTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private ApplyRequest valid() {
        return new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", new BigDecimal("120000.50"), 1, 600, DocumentType.PASSPORT, "P1234567");
    }

    private Set<String> invalidFields(ApplyRequest r) {
        return validator.validate(r).stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    @Test
    void validRequestHasNoViolations() {
        assertTrue(invalidFields(valid()).isEmpty());
    }

    @Test
    void optionalFieldsMayBeNull() {
        ApplyRequest r = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", new BigDecimal("1000"), null, null, DocumentType.PASSPORT, "P1234567");
        assertTrue(invalidFields(r).isEmpty());
    }

    @Test
    void namesMustBeLettersOnly() {
        ApplyRequest r = new ApplyRequest("J0hn", "", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", BigDecimal.TEN, 0, null, DocumentType.PASSPORT, "P1234567");
        assertEquals(Set.of("firstName", "lastName"), invalidFields(r));
    }

    @Test
    void dateOfBirthMustBeInThePast() {
        ApplyRequest r = new ApplyRequest("John", "Doe", LocalDate.now().plusDays(1), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", BigDecimal.TEN, 0, null, DocumentType.PASSPORT, "P1234567");
        assertEquals(Set.of("dateOfBirth"), invalidFields(r));
    }

    @Test
    void emailAndPhoneFormatsAreChecked() {
        ApplyRequest r = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "no-at-sign", "12-34",
                EmploymentType.SALARIED, "Acme", BigDecimal.TEN, 0, null, DocumentType.PASSPORT, "P1234567");
        assertEquals(Set.of("email", "phone"), invalidFields(r));
    }

    @Test
    void salaryMustBeNonNegativeAndHaveAtMostTwoDecimals() {
        ApplyRequest negative = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", new BigDecimal("-1"), 0, null, DocumentType.PASSPORT, "P1234567");
        ApplyRequest tooPrecise = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", new BigDecimal("100.123"), 0, null, DocumentType.PASSPORT, "P1234567");
        assertEquals(Set.of("annualSalary"), invalidFields(negative));
        assertEquals(Set.of("annualSalary"), invalidFields(tooPrecise));
    }

    @Test
    void cardCountAndScoreRangesAreEnforced() {
        ApplyRequest r = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                EmploymentType.SALARIED, "Acme", BigDecimal.TEN, 21, 1001, DocumentType.PASSPORT, "P1234567");
        assertEquals(Set.of("existingCardsCount", "existingCreditScore"), invalidFields(r));
    }

    @Test
    void documentNumberMustBeSixToTwentyAlphanumerics() {
        for (String bad : new String[]{"AB12", "P-1234567", "P123 4567", "A".repeat(21)}) {
            ApplyRequest r = new ApplyRequest("John", "Doe", LocalDate.of(1990, 5, 10), "john@example.com", "+911234567890",
                    EmploymentType.SALARIED, "Acme", BigDecimal.TEN, 0, null, DocumentType.PASSPORT, bad);
            assertEquals(Set.of("documentNumber"), invalidFields(r), "should reject: " + bad);
        }
    }

    @Test
    void mandatoryFieldsCannotBeNull() {
        ApplyRequest r = new ApplyRequest(null, null, null, null, null, null, null, null, null, null, null, null);
        assertEquals(Set.of("firstName", "lastName", "dateOfBirth", "email", "phone", "employmentType",
                "employerName", "annualSalary", "documentType", "documentNumber"), invalidFields(r));
    }
}
