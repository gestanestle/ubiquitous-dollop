package com.mybank.app.dto;

import com.mybank.app.constant.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(name = "CreateTransactionRequest", description = "Payload used to post a credit or debit transaction.")
public record CreateTransactionRequest(

        @Schema(description = "Transaction type that determines whether the balance is increased or decreased.", implementation = TransactionType.class, example = "DEBIT")
        @NotNull(message = "type is required")
        TransactionType type,

        @Schema(description = "Positive transaction amount expressed in the account currency.", example = "25.50")
        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be greater than 0")
        BigDecimal amount,

        @Schema(description = "Optional free-text narrative stored with the transaction.", example = "ATM withdrawal")
        String description
) {
}