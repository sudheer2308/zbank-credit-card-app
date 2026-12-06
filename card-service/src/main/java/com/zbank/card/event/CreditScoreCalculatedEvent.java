package com.zbank.card.event;

public record CreditScoreCalculatedEvent(String applicationId, String customerId, String documentId, int score, String source) {}
