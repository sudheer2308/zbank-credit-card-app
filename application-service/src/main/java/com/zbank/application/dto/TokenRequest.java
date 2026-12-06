package com.zbank.application.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TokenRequest(@NotBlank @Size(max = 50) String username, @NotBlank @Size(max = 100) String password) {}
