package com.mybank.app.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybank.app.constant.ErrorCode;
import com.mybank.app.constant.TransactionType;
import com.mybank.app.dto.CreateTransactionRequest;
import com.mybank.app.dto.PagedResponse;
import com.mybank.app.dto.TransactionResponse;
import com.mybank.app.exception.ApiException;
import com.mybank.app.service.AccountService;
import com.mybank.app.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for AccountController using @WebMvcTest.
 * Tests the HTTP layer with mocked service dependencies.
 * Verifies correct HTTP status codes, response structures, and error handling.
 */
@WebMvcTest(AccountController.class)
@DisplayName("AccountController - Web MVC Tests")
class AccountControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private AccountService accountService;

	@Autowired
	private TransactionService transactionService;

	private UUID accountId;
	private UUID customerId;
	private LocalDateTime now;

	@BeforeEach
	void setup() {
		accountId = UUID.fromString("54c8ee92-83dc-4e2b-9cdf-737d722a8568");
		customerId = UUID.fromString("7b2d2af1-7f63-454d-b937-5a4d3057914e");
		now = LocalDateTime.now();
	}

	/**
	 * Test configuration that provides mock beans for @WebMvcTest.
	 * This approach avoids the deprecated @MockBean annotation in Spring Boot 3.4+.
	 */
	@TestConfiguration
	static class MockBeanConfiguration {
		@Bean
		@Primary
		public AccountService accountService() {
			return mock(AccountService.class);
		}

		@Bean
		@Primary
		public TransactionService transactionService() {
			return mock(TransactionService.class);
		}
	}

	// Post transaction tests

	@Test
	@DisplayName("postTransaction_valid_returns201: Valid debit transaction returns 201 CREATED")
	void postTransaction_valid_returns201() throws Exception {
		// Arrange: Build a valid debit transaction response
		TransactionResponse transactionResponse = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.DEBIT,
				new BigDecimal("250.00"),
				"ATM withdrawal",
				new BigDecimal("750.00"), // balance after
				now
		);

		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("250.00"),
				"ATM withdrawal"
		);

		when(transactionService.postTransaction(eq(accountId), any(CreateTransactionRequest.class), any()))
				.thenReturn(transactionResponse);

		// Act & Assert: POST /api/v1/accounts/{accountId}/transactions
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andDo(print())
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.transactionId").exists())
				.andExpect(jsonPath("$.transactionId").isNotEmpty())
				.andExpect(jsonPath("$.accountId", is(accountId.toString())))
				.andExpect(jsonPath("$.type", is("DEBIT")))
				.andExpect(jsonPath("$.amount", is(250.0)))
				.andExpect(jsonPath("$.description", is("ATM withdrawal")))
				.andExpect(jsonPath("$.balanceAfter", is(750.0)))
				.andExpect(jsonPath("$.transactionDate").exists());
	}

	@Test
	@DisplayName("postTransaction_insufficientFunds_returns422: Insufficient funds returns 422 UNPROCESSABLE_ENTITY")
	void postTransaction_insufficientFunds_returns422() throws Exception {
		// Arrange: Mock service to throw insufficient funds exception
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("5000.00"),
				"Large withdrawal"
		);

		ApiException insufficientFundsException = new ApiException(
				ErrorCode.INSUFFICIENT_FUNDS,
				"Account has insufficient funds: balance 1000.00 cannot cover a debit of 5000.00"
		);

		when(transactionService.postTransaction(eq(accountId), any(CreateTransactionRequest.class), any()))
				.thenThrow(insufficientFundsException);

		// Act & Assert: POST should return 422
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andDo(print())
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.status", is(422)))
				.andExpect(jsonPath("$.error", is("INSUFFICIENT_FUNDS")))
				.andExpect(jsonPath("$.message").exists())
				.andExpect(jsonPath("$.message", containsString("insufficient funds")));
	}

	@Test
	@DisplayName("postTransaction_suspendedCustomer_returns422: Suspended customer returns 422")
	void postTransaction_suspendedCustomer_returns422() throws Exception {
		// Arrange: Mock service to throw customer not active exception
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("100.00"),
				"Deposit"
		);

		ApiException customerNotActiveException = new ApiException(
				ErrorCode.CUSTOMER_NOT_ACTIVE,
				"Customer has status SUSPENDED — new transactions are not permitted"
		);

		when(transactionService.postTransaction(eq(accountId), any(CreateTransactionRequest.class), any()))
				.thenThrow(customerNotActiveException);

		// Act & Assert: POST should return 422
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andDo(print())
				.andExpect(status().isUnprocessableEntity())
				.andExpect(jsonPath("$.status", is(422)))
				.andExpect(jsonPath("$.error", is("CUSTOMER_NOT_ACTIVE")))
				.andExpect(jsonPath("$.message", containsString("SUSPENDED")));
	}

	@Test
	@DisplayName("postTransaction_accountNotFound_returns404: Missing account returns 404")
	void postTransaction_accountNotFound_returns404() throws Exception {
		// Arrange: Mock service to throw resource not found exception
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("100.00"),
				"Test"
		);

		ApiException notFoundException = new ApiException(
				ErrorCode.RESOURCE_NOT_FOUND,
				"Account not found: " + accountId
		);

		when(transactionService.postTransaction(eq(accountId), any(CreateTransactionRequest.class), any()))
				.thenThrow(notFoundException);

		// Act & Assert: POST should return 404
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andDo(print())
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status", is(404)))
				.andExpect(jsonPath("$.error", is("RESOURCE_NOT_FOUND")))
				.andExpect(jsonPath("$.message", containsString("Account not found")));
	}

	@Test
	@DisplayName("postTransaction_withIdempotencyKey_returns201: Idempotency-Key header is accepted")
	void postTransaction_withIdempotencyKey_returns201() throws Exception {
		TransactionResponse transactionResponse = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.CREDIT,
				new BigDecimal("120.00"),
				"Cashback",
				new BigDecimal("1120.00"),
				now
		);

		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("120.00"),
				"Cashback"
		);

		when(transactionService.postTransaction(eq(accountId), any(CreateTransactionRequest.class), any()))
				.thenReturn(transactionResponse);

		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.header("Idempotency-Key", "txn-2026-07-04-0001")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(request)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.type", is("CREDIT")))
				.andExpect(jsonPath("$.amount", is(120.0)));
	}

	@Test
	@DisplayName("postTransaction_invalidRequestBody_returns400: Malformed request returns 400")
	void postTransaction_invalidRequestBody_returns400() throws Exception {
		// Arrange: Missing required 'type' field
		String invalidJson = "{\"amount\": 100.00, \"description\": \"test\"}";

		// Act & Assert: POST should return 400 BAD_REQUEST
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidJson))
				.andDo(print())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)))
				.andExpect(jsonPath("$.error", is("VALIDATION_FAILED")))
				.andExpect(jsonPath("$.message", is("Request validation failed")))
				.andExpect(jsonPath("$.fields").exists());
	}

	@Test
	@DisplayName("postTransaction_amountTooSmall_returns400: Amount validation fails")
	void postTransaction_amountTooSmall_returns400() throws Exception {
		// Arrange: Amount is 0.00, violates @DecimalMin(0.01)
		String invalidJson = "{\"type\": \"DEBIT\", \"amount\": 0.00, \"description\": \"test\"}";

		// Act & Assert: POST should return 400 with field validation error
		mockMvc.perform(post("/api/v1/accounts/{accountId}/transactions", accountId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(invalidJson))
				.andDo(print())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.status", is(400)))
				.andExpect(jsonPath("$.fields.amount").exists());
	}

	// Get transactions

	@Test
	@DisplayName("getTransactions_withPagination_returnsCorrectPage: Paginated transactions returned correctly")
	void getTransactions_withPagination_returnsCorrectPage() throws Exception {
		// Arrange: Build a page of transactions (most recent first)
		LocalDateTime now1 = now;
		LocalDateTime now2 = now.minusMinutes(5);
		LocalDateTime now3 = now.minusMinutes(10);

		TransactionResponse tx1 = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.CREDIT,
				new BigDecimal("1000.00"),
				"Salary",
				new BigDecimal("2000.00"),
				now1
		);

		TransactionResponse tx2 = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.DEBIT,
				new BigDecimal("100.00"),
				"Withdrawal",
				new BigDecimal("1000.00"),
				now2
		);

		TransactionResponse tx3 = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.CREDIT,
				new BigDecimal("500.00"),
				"Refund",
				new BigDecimal("1100.00"),
				now3
		);

		PagedResponse<TransactionResponse> pageResponse = new PagedResponse<>(
				List.of(tx1, tx2, tx3),
				0, // page
				10, // size
				3, // totalElements
				1, // totalPages
				true, // first
				true  // last
		);

		when(transactionService.listTransactions(
				eq(accountId),
				any(),
				any(),
				any(),
				eq(0),
				eq(10)
		)).thenReturn(pageResponse);

		// Act & Assert: GET /api/v1/accounts/{accountId}/transactions
		mockMvc.perform(get("/api/v1/accounts/{accountId}/transactions", accountId)
				.param("page", "0")
				.param("size", "10")
				.contentType(MediaType.APPLICATION_JSON))
				.andDo(print())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content", hasSize(3)))
				.andExpect(jsonPath("$.content[0].type", is("CREDIT")))
				.andExpect(jsonPath("$.content[0].amount", is(1000.0)))
				.andExpect(jsonPath("$.content[0].balanceAfter", is(2000.0)))
				.andExpect(jsonPath("$.content[1].type", is("DEBIT")))
				.andExpect(jsonPath("$.content[1].amount", is(100.0)))
				.andExpect(jsonPath("$.content[2].type", is("CREDIT")))
				.andExpect(jsonPath("$.page", is(0)))
				.andExpect(jsonPath("$.size", is(10)))
				.andExpect(jsonPath("$.totalElements", is(3)))
				.andExpect(jsonPath("$.totalPages", is(1)))
				.andExpect(jsonPath("$.first", is(true)))
				.andExpect(jsonPath("$.last", is(true)));
	}

	@Test
	@DisplayName("getTransactions_withFilters_returnsFilteredResults: Date and type filters applied")
	void getTransactions_withFilters_returnsFilteredResults() throws Exception {
		// Arrange: Page with filtered results (e.g., only DEBIT transactions)
		TransactionResponse tx1 = new TransactionResponse(
				UUID.randomUUID(),
				accountId,
				TransactionType.DEBIT,
				new BigDecimal("50.00"),
				"Coffee",
				new BigDecimal("950.00"),
				now
		);

		PagedResponse<TransactionResponse> pageResponse = new PagedResponse<>(
				List.of(tx1),
				0, 10, 1, 1, true, true
		);

		when(transactionService.listTransactions(
				eq(accountId),
				any(),
				any(),
				eq(TransactionType.DEBIT),
				eq(0),
				eq(10)
		)).thenReturn(pageResponse);

		// Act & Assert: GET with type filter
		mockMvc.perform(get("/api/v1/accounts/{accountId}/transactions", accountId)
				.param("page", "0")
				.param("size", "10")
				.param("type", "DEBIT")
				.contentType(MediaType.APPLICATION_JSON))
				.andDo(print())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content", hasSize(1)))
				.andExpect(jsonPath("$.content[0].type", is("DEBIT")))
				.andExpect(jsonPath("$.totalElements", is(1)));
	}

	@Test
	@DisplayName("getTransactions_accountNotFound_returns404: Non-existent account returns 404")
	void getTransactions_accountNotFound_returns404() throws Exception {
		// Arrange: Mock service to throw not found exception
		ApiException notFoundException = new ApiException(
				ErrorCode.RESOURCE_NOT_FOUND,
				"Account not found: " + accountId
		);

		when(transactionService.listTransactions(
				eq(accountId),
				any(),
				any(),
				any(),
				eq(0),
				eq(10)
		)).thenThrow(notFoundException);

		// Act & Assert: GET should return 404
		mockMvc.perform(get("/api/v1/accounts/{accountId}/transactions", accountId)
				.param("page", "0")
				.param("size", "10")
				.contentType(MediaType.APPLICATION_JSON))
				.andDo(print())
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status", is(404)))
				.andExpect(jsonPath("$.error", is("RESOURCE_NOT_FOUND")));
	}

	@Test
	@DisplayName("getTransactions_largePageSize_clamped: Page size > 100 clamped by service")
	void getTransactions_largePageSize_clamped() throws Exception {
		// Arrange: Request page size 200, but service clamps it to 100
		PagedResponse<TransactionResponse> pageResponse = new PagedResponse<>(
				List.of(),
				0, 100, // size is clamped to 100
				0, 1, true, true
		);

		when(transactionService.listTransactions(
				eq(accountId),
				any(),
				any(),
				any(),
				eq(0),
				eq(200)
		)).thenReturn(pageResponse);

		// Act & Assert: GET with large size parameter
		mockMvc.perform(get("/api/v1/accounts/{accountId}/transactions", accountId)
				.param("page", "0")
				.param("size", "200")
				.contentType(MediaType.APPLICATION_JSON))
				.andDo(print())
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.size", is(100)));
	}
}

