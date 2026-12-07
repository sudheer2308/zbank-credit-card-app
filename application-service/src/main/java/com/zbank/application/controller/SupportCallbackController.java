package com.zbank.application.controller;

import com.zbank.application.dto.SupportCallbackRequest;
import com.zbank.application.dto.SupportCallbackResponse;
import com.zbank.application.service.SupportCallbackService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support/callbacks")
@RequiredArgsConstructor
public class SupportCallbackController {
    private final SupportCallbackService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupportCallbackResponse create(@Valid @RequestBody SupportCallbackRequest request, Authentication auth) {
        return service.create(request, auth.getName());
    }

    @GetMapping
    public List<SupportCallbackResponse> list() {
        return service.list();
    }
}
