package com.mybank.app.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.Map;


@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(name = "ErrorResponse", description = "Standard error payload returned for validation, business-rule, and server failures.")
public record ErrorResponse(
        @Schema(description = "HTTP status code returned by the API.", example = "400")
        int status,
        @Schema(description = "Stable error code for the failure type.", example = "VALIDATION_FAILED")
        String error,
        @Schema(description = "Human-readable summary of the failure.", example = "Request validation failed")
        String message,
        @Schema(description = "Timestamp when the error response was generated.", example = "2026-07-04T13:12:00")
        LocalDateTime timestamp,
        @Schema(description = "Field-level validation or business-rule details keyed by field name when available.", example = "{\"email\":\"already registered\"}")
        Map<String, String> fields
) {

    public static ErrorResponse of(int status, String error, String message) {
        return new ErrorResponse(status, error, message, LocalDateTime.now(), null);
    }

    public static ErrorResponse validation(String message, Map<String, String> fields) {
        return new ErrorResponse(400, "VALIDATION_FAILED", message, LocalDateTime.now(), fields);
    }
}