package com.zbank.application.dto;

import com.zbank.application.entity.CardApplication;
import com.zbank.application.entity.DocumentType;
import com.zbank.application.entity.EmploymentType;
import com.zbank.application.security.FieldEncryptor;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ApplicationEditData(String applicationId, String firstName, String lastName,
        LocalDate dateOfBirth, String email, String phone, EmploymentType employmentType,
        String employerName, BigDecimal annualSalary, Integer existingCardsCount,
        Integer existingCreditScore, DocumentType documentType, String documentNumber, String status, boolean underwritingLocked) {
    public static ApplicationEditData from(CardApplication a, FieldEncryptor encryptor) {
        return new ApplicationEditData(a.getId(), a.getFirstName(), a.getLastName(), a.getDateOfBirth(),
                a.getEmail(), a.getPhone(), a.getEmploymentType(), a.getEmployerName(), a.getAnnualSalary(),
                a.getExistingCardsCount(), a.getExistingCreditScore(), a.getDocumentType(),
                encryptor.decrypt(a.getDocumentNumberEnc()), a.getStatus().name(),
                a.getCreditScore() != null || !"SUBMITTED".equals(a.getStatus().name()));
    }
}
