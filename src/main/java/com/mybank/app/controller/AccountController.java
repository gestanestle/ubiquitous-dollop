package com.mybank.app.controller;

import com.mybank.app.constant.TransactionType;
import com.mybank.app.dto.AccountResponse;
import com.mybank.app.dto.CreateAccountRequest;
import com.mybank.app.dto.CreateTransactionRequest;
import com.mybank.app.dto.ErrorResponse;
import com.mybank.app.dto.PagedResponse;
import com.mybank.app.dto.TransactionResponse;
import com.mybank.app.dto.TransactionSummaryResponse;
import com.mybank.app.service.AccountService;
import com.mybank.app.service.TransactionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.UUID;


@RestController
@RequiredArgsConstructor
@Tag(name = "Account Operations")
public class AccountController {

    private final AccountService accountService;
    private final TransactionService transactionService;

    @PostMapping("/api/v1/customers/{customerId}/accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Open an account for a customer",
            description = "Creates a new account for the specified customer. When omitted, initialBalance defaults to 0.00 and currency defaults to SGD."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Account opened successfully.",
                    content = @Content(schema = @Schema(implementation = AccountResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The request body is invalid.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No customer exists for the supplied customerId.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server-side failure.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            )
    })
    public AccountResponse openAccount(
            @Parameter(
                    description = "Unique identifier of the customer who will own the new account.",
                    example = "7b2d2af1-7f63-454d-b937-5a4d3057914e"
            )
            @PathVariable UUID customerId,
            @Valid @RequestBody CreateAccountRequest request) {
        return accountService.openAccount(customerId, request);
    }

    @PostMapping("/api/v1/accounts/{accountId}/transactions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Post a transaction to an account",
            description = "Applies a credit or debit to the specified account and returns the persisted transaction with the server-calculated balanceAfter value. Supports Idempotency-Key so safe retries return the original result without creating another transaction."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "Transaction posted successfully.",
                    content = @Content(schema = @Schema(implementation = TransactionResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The request body is invalid.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No account exists for the supplied accountId.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "The transaction violates a business rule such as insufficient funds or an inactive customer.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "The supplied Idempotency-Key was already used for a different request payload.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server-side failure.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            )
    })
    public TransactionResponse postTransaction(
            @Parameter(
                    description = "Unique identifier of the account that will receive the transaction.",
                    example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568"
            )
            @PathVariable UUID accountId,
            @Parameter(
                    description = "Optional request key for idempotent retries. Re-sending the same key and same payload returns the original transaction response.",
                    example = "txn-2026-07-04-0001"
            )
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody CreateTransactionRequest request) {
        return transactionService.postTransaction(accountId, request, idempotencyKey);
    }

    @GetMapping("/api/v1/accounts/{accountId}/transactions")
    @Operation(
            summary = "List transactions for an account",
            description = "Returns paginated transactions for the specified account in descending transactionDate order. Optional filters narrow the result by date range and transaction type."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Transaction page returned successfully.",
                    content = @Content(schema = @Schema(implementation = PagedResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "One or more query parameters are invalid.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No account exists for the supplied accountId.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server-side failure.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            )
    })
    public PagedResponse<TransactionResponse> listTransactions(
            @Parameter(
                    description = "Unique identifier of the account whose transactions should be listed.",
                    example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568"
            )
            @PathVariable UUID accountId,
            @Parameter(
                    description = "Zero-based results page to return.",
                    example = "0",
                    schema = @Schema(type = "integer", defaultValue = "0", minimum = "0")
            )
            @RequestParam(defaultValue = "0") int page,
            @Parameter(
                    description = "Requested page size. Values above 100 are clamped to 100 by the service.",
                    example = "10",
                    schema = @Schema(type = "integer", defaultValue = "10", minimum = "1", maximum = "100")
            )
            @RequestParam(defaultValue = "10") int size,
            @Parameter(
                    description = "Optional inclusive lower bound for transactionDate in ISO-8601 date-time format.",
                    example = "2026-07-01T00:00:00",
                    schema = @Schema(type = "string", format = "date-time")
            )
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(
                    description = "Optional inclusive upper bound for transactionDate in ISO-8601 date-time format.",
                    example = "2026-07-04T23:59:59",
                    schema = @Schema(type = "string", format = "date-time")
            )
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @Parameter(
                    description = "Optional transaction type filter.",
                    example = "DEBIT",
                    schema = @Schema(implementation = TransactionType.class)
            )
            @RequestParam(required = false) TransactionType type) {
        return transactionService.listTransactions(accountId, from, to, type, page, size);
    }

    @GetMapping("/api/v1/accounts/{accountId}/transactions/summary")
    @Operation(
            summary = "Get a transaction summary for an account",
            description = "Aggregates total credits, total debits, net balance, and transaction date boundaries for the specified account."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Transaction summary returned successfully.",
                    content = @Content(schema = @Schema(implementation = TransactionSummaryResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "No account exists for the supplied accountId.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected server-side failure.",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))
            )
    })
    public TransactionSummaryResponse getSummary(
            @Parameter(
                    description = "Unique identifier of the account whose summary should be calculated.",
                    example = "54c8ee92-83dc-4e2b-9cdf-737d722a8568"
            )
            @PathVariable UUID accountId) {
        return transactionService.getSummary(accountId);
    }
}