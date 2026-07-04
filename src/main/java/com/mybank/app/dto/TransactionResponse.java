package com.mybank.app.dto;

import com.mybank.app.constant.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(name = "TransactionResponse", description = "Persisted transaction details for an account.")
public record TransactionResponse(
        @Schema(description = "Unique identifier of the transaction.", example = "1a6bc431-a1e3-4dd5-8cf9-87b93749345b")
        UUID transactionId,
        @Schema(description = "Identifier of the account affected by the transaction.", example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568")
        UUID accountId,
        @Schema(description = "Transaction type that was applied.", implementation = TransactionType.class, example = "DEBIT")
        TransactionType type,
        @Schema(description = "Amount posted to the account.", example = "25.50")
        BigDecimal amount,
        @Schema(description = "Narrative stored with the transaction, if supplied.", example = "ATM withdrawal")
        String description,
        @Schema(description = "Account balance after applying the transaction.", example = "1474.50")
        BigDecimal balanceAfter,
        @Schema(description = "Timestamp when the transaction was recorded.", example = "2026-07-04T13:10:00")
        LocalDateTime transactionDate
) {
}