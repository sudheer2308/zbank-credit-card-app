package com.zbank.application.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record AssistantChatRequest(@NotEmpty @Size(max = 12) List<@Valid Turn> messages) {
    public record Turn(@NotBlank @Size(max = 10) String role,
                       @NotBlank @Size(max = 2000) String content) {}
}
