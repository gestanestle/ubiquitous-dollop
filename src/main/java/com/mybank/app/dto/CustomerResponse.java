package com.mybank.app.dto;

import com.mybank.app.constant.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Schema(name = "CustomerResponse", description = "Customer profile including linked accounts.")
public record CustomerResponse(
        @Schema(description = "Unique identifier of the customer.", example = "7b2d2af1-7f63-454d-b937-5a4d3057914e")
        UUID customerId,
        @Schema(description = "Customer full name.", example = "Alicia Tan")
        String fullName,
        @Schema(description = "Unique email address for the customer.", example = "alicia.tan@example.com")
        String email,
        @Schema(description = "Primary contact number for the customer.", example = "+65-9123-4567")
        String phoneNumber,
        @Schema(description = "Lifecycle status of the customer profile.", implementation = AccountStatus.class, example = "ACTIVE")
        AccountStatus accountStatus,
        @Schema(description = "Timestamp when the customer was created.", example = "2026-07-04T13:00:00")
        LocalDateTime createdAt,
        @Schema(description = "Accounts currently linked to the customer profile.")
        List<AccountResponse> accounts
) {
}