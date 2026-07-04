package com.mybank.app.dto;

import com.mybank.app.constant.AccountType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(name = "AccountResponse", description = "Persisted bank account details.")
public record AccountResponse(
        @Schema(description = "Unique identifier of the account.", example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568")
        UUID accountId,
        @Schema(description = "Identifier of the owning customer.", example = "7b2d2af1-7f63-454d-b937-5a4d3057914e")
        UUID customerId,
        @Schema(description = "Type of the account.", implementation = AccountType.class, example = "SAVINGS")
        AccountType accountType,
        @Schema(description = "Current account balance.", example = "1500.00")
        BigDecimal balance,
        @Schema(description = "ISO currency code used by the account.", example = "SGD")
        String currency,
        @Schema(description = "Timestamp when the account was opened.", example = "2026-07-04T13:05:00")
        LocalDateTime createdAt
) {
}