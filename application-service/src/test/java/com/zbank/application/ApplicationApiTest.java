package com.zbank.application;

import com.zbank.application.config.SecurityConfig;
import com.zbank.application.controller.ApplicationController;
import com.zbank.application.controller.AuthController;
import com.zbank.application.dto.ApplicationResponse;
import com.zbank.application.dto.TokenResponse;
import com.zbank.application.entity.ApplicationStatus;
import com.zbank.application.exception.BusinessException;
import com.zbank.application.service.ApplicationService;
import com.zbank.application.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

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

@WebMvcTest(controllers = {ApplicationController.class, AuthController.class}, properties = {
        "security.jwt.secret=unit-test-jwt-secret-0123456789abcdef-xyz",
        "security.rate-limit.token-per-minute=1000"})
@Import(SecurityConfig.class)
class ApplicationApiTest {
    static final String VALID_BODY = """
            {"firstName":"John","lastName":"Doe","dateOfBirth":"1990-05-10","email":"john@example.com",
             "phone":"+911234567890","employmentType":"SALARIED","employerName":"Acme","annualSalary":250000,
             "existingCardsCount":0,"documentType":"PASSPORT","documentNumber":"P1234567"}""";

    @Autowired MockMvc mvc;
    @MockBean ApplicationService applicationService;
    @MockBean AuthService authService;

    private static org.springframework.test.web.servlet.request.RequestPostProcessor customer(String name) {
        return jwt().jwt(j -> j.subject(name)).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private ApplicationResponse submitted() {
        return new ApplicationResponse("A1", ApplicationStatus.SUBMITTED, null, null, null, null, null);
    }

    @Test
    void apply_withoutToken_returns401() throws Exception {
        mvc.perform(post("/api/applications").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void apply_asCustomer_returns202AndPassesTokenSubjectAsOwner() throws Exception {
        when(applicationService.apply(any(), eq("customer1"))).thenReturn(submitted());

        mvc.perform(post("/api/applications").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.applicationId").value("A1"))
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
    }

    @Test
    void apply_asAdmin_returns202AndUsesAdminAsOwnerWhenCustomerIdIsOmitted() throws Exception {
        when(applicationService.apply(any(), eq("admin"))).thenReturn(submitted());

        mvc.perform(post("/api/applications").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.applicationId").value("A1"));
    }

    @Test
    void apply_withInvalidFields_returns400WithFieldDetails() throws Exception {
        String bad = VALID_BODY.replace("+911234567890", "abc").replace("john@example.com", "not-an-email")
                .replace("250000", "-5").replace("P1234567", "x");

        mvc.perform(post("/api/applications").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(bad))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("phone")))
                .andExpect(content().string(containsString("email")))
                .andExpect(content().string(containsString("annualSalary")))
                .andExpect(content().string(containsString("documentNumber")));
    }

    @Test
    void apply_withMalformedJsonOrBadEnum_returns400() throws Exception {
        mvc.perform(post("/api/applications").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY.replace("PASSPORT", "LIBRARY_CARD")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/applications").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void apply_businessRuleViolation_isMappedToItsStatus() throws Exception {
        when(applicationService.apply(any(), any()))
                .thenThrow(new BusinessException(HttpStatus.CONFLICT, "An active application already exists"));

        mvc.perform(post("/api/applications").with(customer("customer1"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("An active application already exists"));
    }

    @Test
    void get_asOwner_returnsApplication() throws Exception {
        when(applicationService.get("A1", "customer1", false)).thenReturn(submitted());

        mvc.perform(get("/api/applications/A1").with(customer("customer1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicationId").value("A1"));
    }

    @Test
    void get_someoneElsesApplication_returns404() throws Exception {
        when(applicationService.get("A1", "customer2", false))
                .thenThrow(new BusinessException(HttpStatus.NOT_FOUND, "Application not found: A1"));

        mvc.perform(get("/api/applications/A1").with(customer("customer2")))
                .andExpect(status().isNotFound());
    }

    @Test
    void get_asAdmin_isFlaggedAsAdmin() throws Exception {
        when(applicationService.get("A1", "admin", true)).thenReturn(submitted());

        mvc.perform(get("/api/applications/A1").with(admin())).andExpect(status().isOk());
        verify(applicationService).get("A1", "admin", true);
    }

    @Test
    void unknownEndpoints_areDeniedEvenWhenAuthenticated() throws Exception {
        mvc.perform(get("/api/anything-else").with(admin())).andExpect(status().isForbidden());
    }

    @Test
    void token_withValidCredentials_returnsBearerToken() throws Exception {
        when(authService.login(any())).thenReturn(new TokenResponse("jwt-value", "Bearer", 1800));

        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"customer1\",\"password\":\"pw\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt-value"))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void token_withBadCredentials_returns401() throws Exception {
        when(authService.login(any())).thenThrow(new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"customer1\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void token_withBlankUsername_returns400() throws Exception {
        mvc.perform(post("/api/auth/token").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"\",\"password\":\"pw\"}"))
                .andExpect(status().isBadRequest());
    }
}
