package com.zbank.application.rag;

public record KnowledgeChunk(String id, String sourceId, String sourceHash, String title,
                             String section, String content) {}
