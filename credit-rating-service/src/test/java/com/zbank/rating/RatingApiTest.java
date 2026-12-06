package com.zbank.rating;

import com.zbank.rating.config.SecurityConfig;
import com.zbank.rating.controller.RatingController;
import com.zbank.rating.entity.CreditRating;
import com.zbank.rating.repository.CreditRatingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RatingController.class, properties = "security.jwt.secret=unit-test-jwt-secret-0123456789abcdef-xyz")
@Import(SecurityConfig.class)
class RatingApiTest {
    @Autowired MockMvc mvc;
    @MockBean CreditRatingRepository repository;

    @Test
    void adminCanReadRating() throws Exception {
        CreditRating r = new CreditRating();
        r.setApplicationId("A1");
        r.setScore(500);
        r.setSource("CALCULATED");
        when(repository.findByApplicationId("A1")).thenReturn(Optional.of(r));

        mvc.perform(get("/api/ratings/A1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(500));
    }

    @Test
    void missingRatingReturns404() throws Exception {
        when(repository.findByApplicationId("nope")).thenReturn(Optional.empty());
        mvc.perform(get("/api/ratings/nope").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void customerIsForbidden() throws Exception {
        mvc.perform(get("/api/ratings/A1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousIsUnauthorized() throws Exception {
        mvc.perform(get("/api/ratings/A1")).andExpect(status().isUnauthorized());
    }
}
