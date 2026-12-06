package com.zbank.application.service;

import com.zbank.application.config.DemoUsersProperties;
import com.zbank.application.dto.TokenRequest;
import com.zbank.application.dto.TokenResponse;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.security.JwtTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final DemoUsersProperties users;
    private final JwtTokenService tokenService;

    public TokenResponse login(TokenRequest request) {
        return users.users().stream()
                .filter(u -> u.username().equals(request.username()))
                .filter(u -> MessageDigest.isEqual(                      // constant-time compare
                        u.password().getBytes(StandardCharsets.UTF_8),
                        request.password().getBytes(StandardCharsets.UTF_8)))
                .findFirst()
                .map(u -> tokenService.issue(u.username(), u.role()))
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));
    }
}
