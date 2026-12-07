package com.zbank.card;

import com.zbank.card.config.SecurityConfig;
import com.zbank.card.controller.CardController;
import com.zbank.card.dto.ChangePinResponse;
import com.zbank.card.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CardController.class, properties = {
        "security.jwt.secret=unit-test-jwt-secret-0123456789abcdef-xyz",
        "security.rate-limit.pin-per-minute=2"})
@Import(SecurityConfig.class)
class PinRateLimitTest {
    @Autowired MockMvc mvc;
    @MockBean CardService cardService;

    @Test
    void thirdPinChangeAttemptWithinAMinuteIsThrottled() throws Exception {
        when(cardService.changePin(any(), any())).thenReturn(new ChangePinResponse("m", "PIN GENERATED", "ok", "A1"));
        String body = "{\"cardNumber\":\"5300001234567893\",\"firstTimePin\":\"4821\",\"documentId\":\"DOC12345\",\"newPin\":\"7391\",\"confirmPin\":\"7391\"}";
        var token = jwt().jwt(j -> j.subject("customer1")).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));

        mvc.perform(post("/api/cards/change-pin").with(token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/cards/change-pin").with(token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
        mvc.perform(post("/api/cards/change-pin").with(token).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isTooManyRequests());
    }
}
