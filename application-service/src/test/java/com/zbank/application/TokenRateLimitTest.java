package com.zbank.application;

import com.zbank.application.config.SecurityConfig;
import com.zbank.application.controller.AuthController;
import com.zbank.application.dto.TokenResponse;
import com.zbank.application.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class, properties = {
        "security.jwt.secret=unit-test-jwt-secret-0123456789abcdef-xyz",
        "security.rate-limit.token-per-minute=2"})
@Import(SecurityConfig.class)
class TokenRateLimitTest {
    @Autowired MockMvc mvc;
    @MockBean AuthService authService;

    @Test
    void thirdLoginWithinAMinuteIsThrottled() throws Exception {
        when(authService.login(any())).thenReturn(new TokenResponse("t", "Bearer", 1800));
        String body = "{\"username\":\"customer1\",\"password\":\"pw\"}";

        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isTooManyRequests());
    }
}
