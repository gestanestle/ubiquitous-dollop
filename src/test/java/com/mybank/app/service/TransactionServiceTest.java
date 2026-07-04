package com.mybank.app.service;

import com.mybank.app.constant.AccountStatus;
import com.mybank.app.constant.AccountType;
import com.mybank.app.constant.ErrorCode;
import com.mybank.app.constant.TransactionType;
import com.mybank.app.dto.CreateTransactionRequest;
import com.mybank.app.dto.TransactionResponse;
import com.mybank.app.entity.Account;
import com.mybank.app.entity.Customer;
import com.mybank.app.entity.Transaction;
import com.mybank.app.exception.ApiException;
import com.mybank.app.repository.AccountRepository;
import com.mybank.app.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pure unit tests for TransactionService.
 * No Spring context, no database, all dependencies mocked.
 * Tests focus on business logic: balance calculations, validations, and state changes.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TransactionService - Pure Unit Tests")
class TransactionServiceTest {

	@Mock
	private AccountRepository accountRepository;

	@Mock
	private TransactionRepository transactionRepository;

	@InjectMocks
	private TransactionService transactionService;

	private UUID accountId;
	private UUID customerId;
	private Account account;
	private Customer customer;

	@BeforeEach
	void setup() {
		accountId = UUID.randomUUID();
		customerId = UUID.randomUUID();

		// Build a customer with ACTIVE status (necessary for transactions)
		customer = Customer.builder()
				.customerId(customerId)
				.fullName("John Doe")
				.email("john.doe@example.com")
				.phoneNumber("555-1234")
				.accountStatus(AccountStatus.ACTIVE)
				.createdAt(LocalDateTime.now())
				.build();

		// Build an account with 1000.00 balance
		account = Account.builder()
				.accountId(accountId)
				.customer(customer)
				.accountType(AccountType.SAVINGS)
				.balance(new BigDecimal("1000.00"))
				.currency("SGD")
				.createdAt(LocalDateTime.now())
				.build();
	}

	// Debit tests

	@Test
	@DisplayName("postDebit_sufficientFunds_updatesBalance: Debit with sufficient funds succeeds")
	void postDebit_sufficientFunds_updatesBalance() {
		// Arrange: Account has 1000.00, requesting 250.00 debit
		BigDecimal debitAmount = new BigDecimal("250.00");
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				debitAmount,
				"ATM withdrawal"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Mock transactionRepository to return the saved transaction
		ArgumentCaptor<Transaction> txnCaptor = ArgumentCaptor.forClass(Transaction.class);
		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
			Transaction tx = invocation.getArgument(0);
			tx.setTransactionId(UUID.randomUUID()); // Simulate ID generation
			return tx;
		});

		// Act: Post the debit
		TransactionResponse response = transactionService.postTransaction(accountId, request);

		// Assert: Balance should be 1000.00 - 250.00 = 750.00
		ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
		verify(accountRepository).save(accountCaptor.capture());

		Account savedAccount = accountCaptor.getValue();
		assertThat(savedAccount.getBalance()).isEqualByComparingTo(new BigDecimal("750.00"));

		// Verify the transaction record
		verify(transactionRepository).save(txnCaptor.capture());

		Transaction savedTransaction = txnCaptor.getValue();
		assertThat(savedTransaction.getType()).isEqualTo(TransactionType.DEBIT);
		assertThat(savedTransaction.getAmount()).isEqualByComparingTo(debitAmount);
		assertThat(savedTransaction.getBalanceAfter()).isEqualByComparingTo(new BigDecimal("750.00"));
		assertThat(savedTransaction.getDescription()).isEqualTo("ATM withdrawal");

		// Verify response
		assertThat(response.transactionId()).isNotNull();
		assertThat(response.accountId()).isEqualTo(accountId);
		assertThat(response.type()).isEqualTo(TransactionType.DEBIT);
		assertThat(response.amount()).isEqualByComparingTo(debitAmount);
		assertThat(response.balanceAfter()).isEqualByComparingTo(new BigDecimal("750.00"));
	}

	@Test
	@DisplayName("postDebit_insufficientFunds_throwsException: Debit exceeding balance throws INSUFFICIENT_FUNDS")
	void postDebit_insufficientFunds_throwsException() {
		// Arrange: Account has 1000.00, requesting 1500.00 debit
		BigDecimal debitAmount = new BigDecimal("1500.00");
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				debitAmount,
				"Attempted large withdrawal"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Act & Assert: Should throw ApiException with INSUFFICIENT_FUNDS
		ApiException exception = assertThrows(ApiException.class, () ->
			transactionService.postTransaction(accountId, request)
		);

		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS);
		assertThat(exception.getMessage()).contains("insufficient funds");

		// Verify that account balance was NOT saved
		verify(accountRepository, never()).save(any(Account.class));
		verify(transactionRepository, never()).save(any(Transaction.class));
	}

	// Credit tests

	@Test
	@DisplayName("postCredit_updatesBalanceCorrectly: Credit transaction adds amount to balance")
	void postCredit_updatesBalanceCorrectly() {
		// Arrange: Account has 1000.00, posting 500.00 credit
		BigDecimal creditAmount = new BigDecimal("500.00");
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				creditAmount,
				"Salary deposit"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Mock transactionRepository to return the saved transaction
		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
			Transaction tx = invocation.getArgument(0);
			tx.setTransactionId(UUID.randomUUID());
			return tx;
		});

		// Act: Post the credit
		TransactionResponse response = transactionService.postTransaction(accountId, request);

		// Assert: Balance should be 1000.00 + 500.00 = 1500.00
		ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
		verify(accountRepository).save(accountCaptor.capture());

		Account savedAccount = accountCaptor.getValue();
		assertThat(savedAccount.getBalance()).isEqualByComparingTo(new BigDecimal("1500.00"));

		// Verify transaction
		ArgumentCaptor<Transaction> txnCaptor = ArgumentCaptor.forClass(Transaction.class);
		verify(transactionRepository).save(txnCaptor.capture());

		Transaction savedTransaction = txnCaptor.getValue();
		assertThat(savedTransaction.getType()).isEqualTo(TransactionType.CREDIT);
		assertThat(savedTransaction.getAmount()).isEqualByComparingTo(creditAmount);
		assertThat(savedTransaction.getBalanceAfter()).isEqualByComparingTo(new BigDecimal("1500.00"));
		assertThat(savedTransaction.getDescription()).isEqualTo("Salary deposit");

		// Verify response
		assertThat(response.balanceAfter()).isEqualByComparingTo(new BigDecimal("1500.00"));
	}

	// Customer status validation tests

	@Test
	@DisplayName("postTransaction_suspendedCustomer_throwsException: Transaction on SUSPENDED customer fails")
	void postTransaction_suspendedCustomer_throwsException() {
		// Arrange: Customer is SUSPENDED
		customer.setAccountStatus(AccountStatus.SUSPENDED);

		BigDecimal debitAmount = new BigDecimal("100.00");
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				debitAmount,
				"Withdrawal"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Act & Assert: Should throw ApiException with CUSTOMER_NOT_ACTIVE
		ApiException exception = assertThrows(ApiException.class, () -> {
			transactionService.postTransaction(accountId, request);
		});

		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CUSTOMER_NOT_ACTIVE);
		assertThat(exception.getMessage()).contains("SUSPENDED");

		// Verify no transaction was created
		verify(accountRepository, never()).save(any(Account.class));
		verify(transactionRepository, never()).save(any(Transaction.class));
	}

	@Test
	@DisplayName("postTransaction_closedCustomer_throwsException: Transaction on CLOSED customer fails")
	void postTransaction_closedCustomer_throwsException() {
		// Arrange: Customer is CLOSED
		customer.setAccountStatus(AccountStatus.CLOSED);

		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("100.00"),
				"Deposit attempt"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Act & Assert: Should throw ApiException with CUSTOMER_NOT_ACTIVE
		ApiException exception = assertThrows(ApiException.class, () -> {
			transactionService.postTransaction(accountId, request);
		});

		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CUSTOMER_NOT_ACTIVE);
		assertThat(exception.getMessage()).contains("CLOSED");

		// Verify no transaction was created
		verify(transactionRepository, never()).save(any(Transaction.class));
	}


	// Edge cases

	@Test
	@DisplayName("postDebit_exactBalance_succeeds: Debit for exact balance amount leaves zero")
	void postDebit_exactBalance_succeeds() {
		// Arrange: Account has 1000.00, debiting exactly 1000.00
		BigDecimal debitAmount = new BigDecimal("1000.00");
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.DEBIT,
				debitAmount,
				"Full withdrawal"
		);

		when(accountRepository.findById(any(UUID.class))).thenReturn(Optional.of(account));

		// Mock transactionRepository to return the saved transaction
		when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation -> {
			Transaction tx = invocation.getArgument(0);
			tx.setTransactionId(UUID.randomUUID());
			return tx;
		});

		// Act
		TransactionResponse response = transactionService.postTransaction(accountId, request);

		// Assert: Balance should be exactly 0.00
		ArgumentCaptor<Account> accountCaptor = ArgumentCaptor.forClass(Account.class);
		verify(accountRepository).save(accountCaptor.capture());

		Account savedAccount = accountCaptor.getValue();
		assertThat(savedAccount.getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
		assertThat(response.balanceAfter()).isEqualByComparingTo(BigDecimal.ZERO);
	}

	@Test
	@DisplayName("postTransaction_accountNotFound_throwsException: Non-existent account throws RESOURCE_NOT_FOUND")
	void postTransaction_accountNotFound_throwsException() {
		// Arrange: Account doesn't exist
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("100.00"),
				"Test"
		);

		UUID nonExistentAccountId = UUID.randomUUID();
		when(accountRepository.findById(nonExistentAccountId)).thenReturn(Optional.empty());

		// Act & Assert
		ApiException exception = assertThrows(ApiException.class, () -> {
			transactionService.postTransaction(nonExistentAccountId, request);
		});

		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
		assertThat(exception.getMessage()).contains("Account not found");
	}

	@Test
	@DisplayName("postTransaction_duplicateIdempotencyKey_returnsOriginal: Replay returns original transaction without extra writes")
	void postTransaction_duplicateIdempotencyKey_returnsOriginal() {
		CreateTransactionRequest request = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("250.00"),
				"Salary deposit"
		);

		Transaction existingTransaction = Transaction.builder()
				.transactionId(UUID.randomUUID())
				.account(account)
				.type(TransactionType.CREDIT)
				.amount(new BigDecimal("250.00"))
				.description("Salary deposit")
				.idempotencyKey("idem-001")
				.balanceAfter(new BigDecimal("1250.00"))
				.transactionDate(LocalDateTime.now())
				.build();

		when(transactionRepository.findByAccountAccountIdAndIdempotencyKey(accountId, "idem-001"))
				.thenReturn(Optional.of(existingTransaction));

		TransactionResponse response = transactionService.postTransaction(accountId, request, "idem-001");

		assertThat(response.transactionId()).isEqualTo(existingTransaction.getTransactionId());
		assertThat(response.balanceAfter()).isEqualByComparingTo(new BigDecimal("1250.00"));
		verify(accountRepository, never()).findById(any(UUID.class));
		verify(accountRepository, never()).save(any(Account.class));
		verify(transactionRepository, never()).save(any(Transaction.class));
	}

	@Test
	@DisplayName("postTransaction_idempotencyKeyReusedWithDifferentPayload_throwsConflict")
	void postTransaction_idempotencyKeyReusedWithDifferentPayload_throwsConflict() {
		CreateTransactionRequest newRequest = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("100.00"),
				"ATM withdrawal"
		);

		Transaction existingTransaction = Transaction.builder()
				.transactionId(UUID.randomUUID())
				.account(account)
				.type(TransactionType.CREDIT)
				.amount(new BigDecimal("100.00"))
				.description("Salary deposit")
				.idempotencyKey("idem-002")
				.balanceAfter(new BigDecimal("1100.00"))
				.transactionDate(LocalDateTime.now())
				.build();

		when(transactionRepository.findByAccountAccountIdAndIdempotencyKey(accountId, "idem-002"))
				.thenReturn(Optional.of(existingTransaction));

		ApiException exception = assertThrows(ApiException.class, () ->
				transactionService.postTransaction(accountId, newRequest, "idem-002")
		);

		assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.IDEMPOTENCY_KEY_CONFLICT);
		verify(accountRepository, never()).findById(any(UUID.class));
		verify(accountRepository, never()).save(any(Account.class));
		verify(transactionRepository, never()).save(any(Transaction.class));
	}
}

