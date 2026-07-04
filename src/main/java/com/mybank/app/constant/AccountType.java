package com.mybank.app.constant;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Supported bank account categories.")
public enum AccountType {
    @Schema(description = "Savings account for day-to-day deposits and withdrawals.")
    SAVINGS,
    @Schema(description = "Current account designed for frequent transactions.")
    CURRENT,
    @Schema(description = "Fixed deposit account with funds placed for a term.")
    FIXED_DEPOSIT
}
