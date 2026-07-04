package com.mybank.app.constant;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 *
 * SUSPENDED and CLOSED customers cannot post new transactions on any of
 * their accounts.
 */
@Schema(description = "Lifecycle status of a customer profile.")
public enum AccountStatus {
    @Schema(description = "Customer can create transactions on linked accounts.")
    ACTIVE,
    @Schema(description = "Customer exists but cannot post new transactions.")
    SUSPENDED,
    @Schema(description = "Customer is closed and cannot post new transactions.")
    CLOSED
}
