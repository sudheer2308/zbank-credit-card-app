package com.zbank.card.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateTransactionControlsRequest(
        @NotEmpty @Size(min = 8, max = 8) List<@Valid TransactionControlUpdate> controls) { }
