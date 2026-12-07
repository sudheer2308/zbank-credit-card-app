package com.zbank.application.rag;

public record KnowledgeReindexResponse(int indexedChunks, int skippedSources) {}
