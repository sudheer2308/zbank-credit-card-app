package com.zbank.rating.event;

public record CreditScoreCalculatedEvent(String applicationId, String customerId, String documentId, int score, String source) {}
