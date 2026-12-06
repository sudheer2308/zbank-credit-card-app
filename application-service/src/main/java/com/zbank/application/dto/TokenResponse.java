package com.zbank.application.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {}
