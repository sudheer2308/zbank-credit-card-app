package com.zbank.card.controller;

import com.zbank.card.dto.*;
import com.zbank.card.service.CardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {
    private final CardService service;

    @GetMapping("/application/{applicationId}")
    public CardResponse getByApplication(@PathVariable String applicationId, Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.getByApplication(applicationId, auth.getName(), admin);
    }

    @PostMapping("/change-pin")
    public ChangePinResponse changePin(@Valid @RequestBody ChangePinRequest request, Authentication auth) {
        return service.changePin(request, auth.getName());
    }

    @GetMapping("/{applicationId}/controls")
    public List<TransactionControlResponse> getControls(@PathVariable String applicationId, Authentication auth) {
        return service.getControls(applicationId, auth.getName());
    }

    @PutMapping("/{applicationId}/controls")
    public List<TransactionControlResponse> updateControls(@PathVariable String applicationId,
            @Valid @RequestBody UpdateTransactionControlsRequest request, Authentication auth) {
        return service.updateControls(applicationId, auth.getName(), request);
    }

    @GetMapping("/{applicationId}/balance")
    public CardBalanceResponse getBalance(@PathVariable String applicationId, Authentication auth) {
        return service.getBalance(applicationId, auth.getName());
    }

    @GetMapping("/{applicationId}/transactions")
    public List<TransactionResponse> getTransactions(@PathVariable String applicationId, Authentication auth) {
        return service.getTransactions(applicationId, auth.getName());
    }

    /** Local demo authorization endpoint; a real card processor would call the same rules internally. */
    @PostMapping("/{applicationId}/transactions")
    public TransactionResponse authorizeTransaction(@PathVariable String applicationId,
            @Valid @RequestBody AuthorizeTransactionRequest request, Authentication auth) {
        return service.authorizeTransaction(applicationId, auth.getName(), request);
    }

    @PostMapping("/{applicationId}/payments")
    public PaymentResponse payNow(@PathVariable String applicationId, @Valid @RequestBody PayCardRequest request,
                                  Authentication auth) {
        return service.payNow(applicationId, auth.getName(), request);
    }

    @GetMapping("/{applicationId}/payments")
    public List<PaymentResponse> getPayments(@PathVariable String applicationId, Authentication auth) {
        return service.getPayments(applicationId, auth.getName());
    }

    @PostMapping("/{applicationId}/transactions/{transactionId}/fraud-report")
    public FraudReportResponse reportFraud(@PathVariable String applicationId, @PathVariable Long transactionId,
            @Valid @RequestBody ReportFraudRequest request, Authentication auth) {
        return service.reportFraud(applicationId, transactionId, auth.getName(), request);
    }

    @PostMapping("/{applicationId}/lost-card")
    public ServiceRequestResponse reportLostCard(@PathVariable String applicationId,
            @Valid @RequestBody LostCardRequest request, Authentication auth) {
        return service.reportLostCard(applicationId, auth.getName(), request);
    }

    @PostMapping("/{applicationId}/credit-limit-increase")
    public ServiceRequestResponse requestCreditLimitIncrease(@PathVariable String applicationId,
            @Valid @RequestBody CreditLimitRequest request, Authentication auth) {
        return service.requestCreditLimitIncrease(applicationId, auth.getName(), request);
    }

    @GetMapping("/service-requests")
    public List<ServiceRequestResponse> getServiceRequests(Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.getServiceRequests(auth.getName(), admin);
    }

    @GetMapping("/fraud-reports")
    public List<FraudReportResponse> getFraudReports(Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.getFraudReports(auth.getName(), admin);
    }

    @PostMapping("/admin/service-requests/{requestId}/decision")
    public ServiceRequestResponse decideServiceRequest(@PathVariable Long requestId,
            @Valid @RequestBody ServiceRequestDecision request) {
        return service.decideServiceRequest(requestId, request.decision().toUpperCase(java.util.Locale.ROOT), request.message());
    }

    @PostMapping("/admin/fraud-reports/{reportId}/resolve")
    public FraudReportResponse resolveFraudReport(@PathVariable Long reportId,
            @Valid @RequestBody ResolveFraudRequest request) {
        return service.resolveFraudReport(reportId, request.resolution());
    }

    @GetMapping("/{applicationId}/statement.pdf")
    public ResponseEntity<byte[]> pdfStatement(@PathVariable String applicationId, Authentication auth) {
        byte[] bytes = service.statementPdf(applicationId, auth.getName());
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("zbank-statement-" + applicationId + ".pdf", StandardCharsets.UTF_8).build().toString())
                .body(bytes);
    }

    @GetMapping("/{applicationId}/statement.xlsx")
    public ResponseEntity<byte[]> excelStatement(@PathVariable String applicationId, Authentication auth) {
        byte[] bytes = service.statementExcel(applicationId, auth.getName());
        MediaType xlsx = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        return ResponseEntity.ok().contentType(xlsx)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("zbank-statement-" + applicationId + ".xlsx", StandardCharsets.UTF_8).build().toString())
                .body(bytes);
    }
}
