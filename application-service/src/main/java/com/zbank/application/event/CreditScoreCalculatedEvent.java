package com.zbank.application.event;

public record CreditScoreCalculatedEvent(String applicationId, String customerId, String documentId, int score, String source) {}
