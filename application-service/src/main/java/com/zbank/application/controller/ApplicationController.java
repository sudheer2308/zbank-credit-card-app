package com.zbank.application.controller;

import com.zbank.application.dto.ApplicationResponse;
import com.zbank.application.dto.ApplyRequest;
import com.zbank.application.service.ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/applications")
@RequiredArgsConstructor
public class ApplicationController {
    private final ApplicationService service;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApplicationResponse apply(@Valid @RequestBody ApplyRequest request, Authentication auth,
                                     @RequestParam(required = false) String customerId) {
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        String ownerId = admin && customerId != null && !customerId.trim().isEmpty()
                ? customerId.trim() : auth.getName();
        return service.apply(request, ownerId);
    }

    @GetMapping
    public java.util.List<com.zbank.application.dto.ApplicationSummary> list(Authentication auth) {
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.list(auth.getName(), admin);
    }

    @GetMapping("/{id}/edit")
    public com.zbank.application.dto.ApplicationEditData getEditable(@PathVariable String id, Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.getEditable(id, admin);
    }

    @PutMapping("/{id}")
    public ApplicationResponse edit(@PathVariable String id, @Valid @RequestBody ApplyRequest request,
                                    Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.edit(id, request, admin);
    }

    @PostMapping("/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable String id, @Valid @RequestBody com.zbank.application.dto.RejectRequest request,
                       Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        service.reject(id, request.message(), admin);
    }

    @GetMapping("/{id}")
    public ApplicationResponse get(@PathVariable String id, Authentication auth) {
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return service.get(id, auth.getName(), admin);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id, Authentication auth) {
        boolean admin = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        service.delete(id, auth.getName(), admin);
    }

}
