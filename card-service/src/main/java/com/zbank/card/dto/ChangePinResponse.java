package com.zbank.card.dto;

public record ChangePinResponse(String cardNumberMasked, String auditEvent, String message, String applicationId) {}
