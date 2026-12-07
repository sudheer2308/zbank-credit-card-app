package com.zbank.application.dto;

import java.util.List;

public record AssistantChatResponse(String reply, String action, List<AssistantSource> sources) {}
