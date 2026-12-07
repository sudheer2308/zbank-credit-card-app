package com.zbank.card.dto;
import jakarta.validation.constraints.Size;
public record LostCardRequest(boolean replacementRequested, @Size(max = 500) String message) { }
