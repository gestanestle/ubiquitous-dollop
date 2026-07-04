package com.mybank.app.constant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Transaction direction applied to an account balance.")
public enum TransactionType {
    @Schema(description = "Adds funds to the account balance.")
    CREDIT,
    @Schema(description = "Subtracts funds from the account balance.")
    DEBIT
}
