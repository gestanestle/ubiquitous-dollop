package com.mybank.app.dto;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(name = "CreateCustomerRequest", description = "Payload used to register a new customer.")
public record CreateCustomerRequest(

        @Schema(description = "Customer full name as it should appear in banking records.", example = "Alicia Tan")
        @NotBlank(message = "fullName is required")
        String fullName,

        @Schema(description = "Unique email address for the customer profile.", example = "alicia.tan@example.com")
        @NotBlank(message = "email is required")
        @Email(message = "must be a well-formed email address")
        String email,

        @Schema(description = "Primary contact number for the customer.", example = "+65-9123-4567")
        @NotBlank(message = "phoneNumber is required")
        String phoneNumber
) {
}