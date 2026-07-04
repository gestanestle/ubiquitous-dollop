package com.mybank.app.exception;

import com.mybank.app.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // 400

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(fieldError -> fields.put(fieldError.getField(), fieldError.getDefaultMessage()));
        log.debug("Validation failed: {}", fields);
        return ErrorResponse.validation("Request validation failed", fields);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        String expected = ex.getRequiredType() != null ? ex.getRequiredType().getSimpleName() : "a different type";
        Map<String, String> fields = Map.of(
                ex.getName(), "must be a valid " + expected + ", was '" + ex.getValue() + "'"
        );
        log.debug("Type mismatch on param '{}': {}", ex.getName(), fields);
        return ErrorResponse.validation("Request validation failed", fields);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ErrorResponse handleMalformedJson(HttpMessageNotReadableException ex) {
        log.debug("Malformed request body: {}", ex.getMessage());
        return ErrorResponse.validation("Request validation failed", Map.of("body", "malformed or unreadable JSON"));
    }

    // App-level - business rule violations

    /**
     * Single handler for every business/lookup error — duplicate email,
     * resource not found, insufficient funds, suspended customer,
     * and any future case.
     */
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex) {
        HttpStatus status = ex.getErrorCode().getHttpStatus();
        log.warn("Business error [{}]: {}", ex.getErrorCode(), ex.getMessage());

        ErrorResponse body = ex.getFields() != null
                ? ErrorResponse.validation(ex.getMessage(), ex.getFields())
                : ErrorResponse.of(status.value(), ex.getErrorCode().name(), ex.getMessage());

        return ResponseEntity.status(status).body(body);
    }

    // 404 Not Found

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ErrorResponse handleResourceNotFound(NoResourceFoundException ex) {
        // Log as WARN or DEBUG instead of ERROR so it stays out of your critical logs
        log.warn("Resource not found: {}", ex.getMessage());

        return ErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "RESOURCE_NOT_FOUND",
                "The requested static resource was not found"
        );
    }

    // 409 — concurrent update detected by optimistic lock

    @ExceptionHandler(OptimisticLockingFailureException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public ErrorResponse handleOptimisticLock(OptimisticLockingFailureException ex) {
        log.warn("Optimistic locking failure: {}", ex.getMessage());
        return ErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                "CONCURRENT_UPDATE",
                "The resource was modified by another request — please retry"
        );
    }

    // ─── 500 — last resort ───

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public ErrorResponse handleUnexpected(Exception ex) {
        log.error("Unhandled exception", ex);
        return ErrorResponse.of(HttpStatus.INTERNAL_SERVER_ERROR.value(), "INTERNAL_ERROR", "An unexpected error occurred");
    }
}