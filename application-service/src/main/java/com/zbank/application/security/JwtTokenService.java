package com.zbank.application.security;

import com.zbank.application.config.SecurityConfig;
import com.zbank.application.dto.TokenResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@Slf4j
public class JwtTokenService {
    private final JwtEncoder encoder;
    private final long ttlSeconds;

    public JwtTokenService(JwtEncoder encoder, @Value("${security.jwt.ttl-seconds:1800}") long ttlSeconds) {
        this.encoder = encoder;
        this.ttlSeconds = ttlSeconds;
    }

    public TokenResponse issue(String username, String role) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(SecurityConfig.ISSUER)
                .subject(username)
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .claim("roles", List.of("ROLE_" + role))
                .build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        log.info("Issued JWT token for user {} with role {} (expires in {} seconds)", username, role, ttlSeconds);
        return new TokenResponse(token, "Bearer", ttlSeconds);
    }
}
