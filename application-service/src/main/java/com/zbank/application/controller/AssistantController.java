package com.zbank.application.controller;

import com.zbank.application.dto.AssistantChatRequest;
import com.zbank.application.dto.AssistantChatResponse;
import com.zbank.application.service.OpenAiAssistantService;
import com.zbank.application.rag.KnowledgeReindexResponse;
import com.zbank.application.rag.RagKnowledgeService;
import com.zbank.application.exception.BusinessException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assistant")
@RequiredArgsConstructor
public class AssistantController {
    private final OpenAiAssistantService assistant;
    private final ObjectProvider<RagKnowledgeService> knowledgeProvider;

    @PostMapping("/chat")
    public AssistantChatResponse chat(@Valid @RequestBody AssistantChatRequest request) {
        return assistant.chat(request);
    }

    @PostMapping("/knowledge/reindex")
    public KnowledgeReindexResponse reindexKnowledge() {
        RagKnowledgeService knowledge = knowledgeProvider.getIfAvailable();
        if (knowledge == null) throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                "Approved-document retrieval is disabled. Set RAG_ENABLED=true to enable it.");
        return knowledge.reindex();
    }
}
