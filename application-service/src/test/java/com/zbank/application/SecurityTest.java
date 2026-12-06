package com.zbank.application;

import com.zbank.application.config.DemoUsersProperties;
import com.zbank.application.config.DemoUsersProperties.DemoUser;
import com.zbank.application.config.SecurityConfig;
import com.zbank.application.dto.TokenRequest;
import com.zbank.application.dto.TokenResponse;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.security.FieldEncryptor;
import com.zbank.application.security.JwtTokenService;
import com.zbank.application.security.RateLimitFilter;
import com.zbank.application.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import javax.crypto.SecretKey;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityTest {
    static final String SECRET = "unit-test-jwt-secret-0123456789abcdef-xyz";

    private AuthService authService(SecurityConfig cfg, SecretKey key) {
        JwtEncoder encoder = cfg.jwtEncoder(key);
        DemoUsersProperties users = new DemoUsersProperties(List.of(
                new DemoUser("customer1", "pw1", "CUSTOMER"), new DemoUser("admin", "pw2", "ADMIN")));
        return new AuthService(users, new JwtTokenService(encoder, 600));
    }

    @Test
    void issuedTokenIsValidAndCarriesSubjectAndRole() {
        SecurityConfig cfg = new SecurityConfig();
        SecretKey key = cfg.jwtSecretKey(SECRET);
        TokenResponse token = authService(cfg, key).login(new TokenRequest("customer1", "pw1"));

        Jwt jwt = cfg.jwtDecoder(key).decode(token.accessToken());
        assertEquals("customer1", jwt.getSubject());
        assertEquals(List.of("ROLE_CUSTOMER"), jwt.getClaimAsStringList("roles"));
        assertEquals(SecurityConfig.ISSUER, jwt.getIssuer().toString());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        SecurityConfig cfg = new SecurityConfig();
        SecretKey attackerKey = cfg.jwtSecretKey("attacker-secret-0123456789abcdef-0123456789");
        String forged = authService(cfg, attackerKey).login(new TokenRequest("admin", "pw2")).accessToken();

        JwtDecoder decoder = cfg.jwtDecoder(cfg.jwtSecretKey(SECRET));
        assertThrows(Exception.class, () -> decoder.decode(forged));
    }

    @Test
    void wrongPasswordIsRejected() {
        SecurityConfig cfg = new SecurityConfig();
        AuthService auth = authService(cfg, cfg.jwtSecretKey(SECRET));
        assertThrows(BusinessException.class, () -> auth.login(new TokenRequest("customer1", "nope")));
        assertThrows(BusinessException.class, () -> auth.login(new TokenRequest("ghost", "pw1")));
    }

    @Test
    void shortJwtSecretIsRefused() {
        assertThrows(IllegalStateException.class, () -> new SecurityConfig().jwtSecretKey("too-short"));
    }

    @Test
    void encryptorRoundTripsAndUsesRandomIv() {
        FieldEncryptor enc = new FieldEncryptor("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        String a = enc.encrypt("P1234567");
        assertNotEquals(a, enc.encrypt("P1234567"));
        assertEquals("P1234567", enc.decrypt(a));
    }

    @Test
    void rateLimiterReturns429AfterLimit() throws Exception {
        RateLimitFilter filter = new RateLimitFilter("POST", "/api/auth/token", 3, 60_000);
        int lastStatus = 0;
        for (int i = 0; i < 4; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/token");
            req.setRemoteAddr("10.0.0.1");
            MockHttpServletResponse res = new MockHttpServletResponse();
            filter.doFilter(req, res, new MockFilterChain());
            lastStatus = res.getStatus();
        }
        assertEquals(429, lastStatus);
    }
}
