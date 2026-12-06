package com.zbank.card.controller;

import com.zbank.card.dto.CardResponse;
import com.zbank.card.dto.ChangePinRequest;
import com.zbank.card.dto.ChangePinResponse;
import com.zbank.card.service.CardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {
    private final CardService service;

    @GetMapping("/application/{applicationId}")
    public CardResponse getByApplication(@PathVariable String applicationId, Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.getByApplication(applicationId, auth.getName(), admin);
    }

    @PostMapping("/change-pin")
    public ChangePinResponse changePin(@Valid @RequestBody ChangePinRequest request, Authentication auth) {
        return service.changePin(request, auth.getName());
    }
}
