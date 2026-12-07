package com.zbank.card;

import com.zbank.card.config.SecurityConfig;
import com.zbank.card.controller.CardController;
import com.zbank.card.dto.CardResponse;
import com.zbank.card.dto.ChangePinResponse;
import com.zbank.card.exception.BusinessException;
import com.zbank.card.service.CardService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CardController.class, properties = {
        "security.jwt.secret=unit-test-jwt-secret-0123456789abcdef-xyz",
        "security.rate-limit.pin-per-minute=1000"})
@Import(SecurityConfig.class)
class CardApiTest {
    static final String PIN_BODY = """
            {"cardNumber":"5300001234567893","firstTimePin":"4821","documentId":"DOC12345",
             "newPin":"7391","confirmPin":"7391"}""";

    @Autowired MockMvc mvc;
    @MockBean CardService cardService;

    private static RequestPostProcessor customer(String name) {
        return jwt().jwt(j -> j.subject(name)).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void changePin_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/cards/change-pin").contentType(MediaType.APPLICATION_JSON).content(PIN_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void changePin_asAdmin_returns403() throws Exception {
        mvc.perform(post("/api/cards/change-pin").with(admin()).contentType(MediaType.APPLICATION_JSON).content(PIN_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void changePin_success_returnsAuditEvent() throws Exception {
        when(cardService.changePin(any(), eq("customer1")))
                .thenReturn(new ChangePinResponse("**** **** **** 3893", "PIN GENERATED", "PIN updated successfully", "A1"));

        mvc.perform(post("/api/cards/change-pin").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(PIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.auditEvent").value("PIN GENERATED"));
    }

    @Test
    void changePin_validatesFormats() throws Exception {
        String bad = PIN_BODY.replace("5300001234567893", "1234").replace("\"4821\"", "\"48a1\"")
                .replace("\"7391\"", "\"73\"");

        mvc.perform(post("/api/cards/change-pin").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("cardNumber")))
                .andExpect(content().string(containsString("firstTimePin")))
                .andExpect(content().string(containsString("newPin")));
    }

    @Test
    void changePin_missingFields_returns400() throws Exception {
        mvc.perform(post("/api/cards/change-pin").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changePin_serviceErrorsKeepTheirStatus() throws Exception {
        when(cardService.changePin(any(), any())).thenThrow(new BusinessException(HttpStatus.LOCKED, "Card is blocked"));

        mvc.perform(post("/api/cards/change-pin").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(PIN_BODY))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.message").value("Card is blocked"));
    }

    @Test
    void getCard_asOwner_returnsMaskedNumberOnly() throws Exception {
        when(cardService.getByApplication("A1", "customer1", false))
                .thenReturn(new CardResponse("A1", "**** **** **** 3893", "PLATINUM", new BigDecimal("40000"), "ACTIVE", false,
                        false, null, BigDecimal.ZERO, new BigDecimal("40000")));

        mvc.perform(get("/api/cards/application/A1").with(customer("customer1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cardNumberMasked").value("**** **** **** 3893"))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("5300001234567893"))));
    }

    @Test
    void getCard_asAdmin_isFlaggedAsAdmin() throws Exception {
        when(cardService.getByApplication("A1", "admin", true))
                .thenReturn(new CardResponse("A1", "**** **** **** 3893", "GOLD", new BigDecimal("20000"), "ACTIVE", true,
                        true, null, BigDecimal.ZERO, new BigDecimal("20000")));

        mvc.perform(get("/api/cards/application/A1").with(admin())).andExpect(status().isOk());
        verify(cardService).getByApplication("A1", "admin", true);
    }
}
