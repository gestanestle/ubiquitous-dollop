package com.mybank.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(name = "TransactionSummaryResponse", description = "Aggregate transaction totals and time boundaries for an account.")
public record TransactionSummaryResponse(
        @Schema(description = "Identifier of the summarized account.", example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568")
        UUID accountId,
        @Schema(description = "Sum of all credit transaction amounts.", example = "2000.00")
        BigDecimal totalCredits,
        @Schema(description = "Sum of all debit transaction amounts.", example = "525.50")
        BigDecimal totalDebits,
        @Schema(description = "Net balance movement calculated as totalCredits minus totalDebits.", example = "1474.50")
        BigDecimal netBalance,
        @Schema(description = "Total number of transactions included in the summary.", example = "8")
        long transactionCount,
        @Schema(description = "Timestamp of the oldest transaction for the account, or null when no transactions exist.", example = "2026-07-01T09:00:00")
        LocalDateTime earliestTransaction,
        @Schema(description = "Timestamp of the most recent transaction for the account, or null when no transactions exist.", example = "2026-07-04T13:10:00")
        LocalDateTime latestTransaction
) {
}