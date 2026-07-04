package com.mybank.app.dto;


import com.mybank.app.constant.AccountType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(name = "CreateAccountRequest", description = "Payload used to open a new bank account.")
public record CreateAccountRequest(

        @Schema(description = "Type of account to open.", implementation = AccountType.class, example = "SAVINGS")
        @NotNull(message = "accountType is required")
        AccountType accountType,

        @Schema(description = "Optional opening balance. Defaults to 0.00 when omitted.", example = "1500.00", defaultValue = "0.00")
        @DecimalMin(value = "0.00", message = "initialBalance cannot be negative")
        BigDecimal initialBalance,

        @Schema(description = "Optional ISO currency code for the account. Defaults to SGD when omitted or blank.", example = "SGD", defaultValue = "SGD")
        String currency
) {
}