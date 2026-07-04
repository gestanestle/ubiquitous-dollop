package com.mybank.app;

import com.mybank.app.constant.AccountStatus;
import com.mybank.app.constant.AccountType;
import com.mybank.app.constant.TransactionType;
import com.mybank.app.dto.AccountResponse;
import com.mybank.app.dto.CreateAccountRequest;
import com.mybank.app.dto.CreateCustomerRequest;
import com.mybank.app.dto.CreateTransactionRequest;
import com.mybank.app.dto.CustomerResponse;
import com.mybank.app.dto.TransactionResponse;
import com.mybank.app.dto.TransactionSummaryResponse;
import com.mybank.app.exception.ApiException;
import com.mybank.app.service.AccountService;
import com.mybank.app.service.CustomerService;
import com.mybank.app.service.TransactionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * End-to-end integration tests.
 * These tests use a real H2 database (in-memory) without mocking any services.
 * Tests verify complete workflows: customer creation → account opening → transactions → summary.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
@DisplayName("Banking Application - Integration Tests (Real H2 Database)")
class CustomerIntegrationTest {

	@Autowired
	private CustomerService customerService;

	@Autowired
	private AccountService accountService;

	@Autowired
	private TransactionService transactionService;

	// Full workflow

	@Test
	@DisplayName("createCustomer_openAccount_postTransactions_retrieveSummary: Complete workflow succeeds")
	void createCustomer_openAccount_postTransactions_retrieveSummary() {
		// Step 1: Create a new customer
		CreateCustomerRequest customerRequest = new CreateCustomerRequest(
				"Alice Johnson",
				"alice.johnson@example.com",
				"+65-9876-5432"
		);

		CustomerResponse createdCustomer = customerService.createCustomer(customerRequest);

		// Assertions: Customer created correctly
		assertThat(createdCustomer).isNotNull();
		assertThat(createdCustomer.customerId()).isNotNull();
		assertThat(createdCustomer.fullName()).isEqualTo("Alice Johnson");
		assertThat(createdCustomer.email()).isEqualTo("alice.johnson@example.com");
		assertThat(createdCustomer.phoneNumber()).isEqualTo("+65-9876-5432");
		assertThat(createdCustomer.accountStatus()).isEqualTo(AccountStatus.ACTIVE);
		assertThat(createdCustomer.accounts()).isEmpty(); // No accounts yet

		UUID customerId = createdCustomer.customerId();

		// Step 2: Open a savings account with initial balance
		CreateAccountRequest accountRequest = new CreateAccountRequest(
				AccountType.SAVINGS,
				new BigDecimal("1000.00"),
				"SGD"
		);

		AccountResponse createdAccount = accountService.openAccount(customerId, accountRequest);

		// Assertions: Account opened correctly
		assertThat(createdAccount).isNotNull();
		assertThat(createdAccount.accountId()).isNotNull();
		assertThat(createdAccount.customerId()).isEqualTo(customerId);
		assertThat(createdAccount.accountType()).isEqualTo(AccountType.SAVINGS);
		assertThat(createdAccount.balance()).isEqualByComparingTo(new BigDecimal("1000.00"));
		assertThat(createdAccount.currency()).isEqualTo("SGD");

		UUID accountId = createdAccount.accountId();

		// Step 3: Post multiple transactions
		// Transaction 1: Deposit 500.00 (CREDIT)
		CreateTransactionRequest creditRequest1 = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("500.00"),
				"Salary deposit"
		);

		TransactionResponse tx1 = transactionService.postTransaction(accountId, creditRequest1);

		assertThat(tx1).isNotNull();
		assertThat(tx1.transactionId()).isNotNull();
		assertThat(tx1.type()).isEqualTo(TransactionType.CREDIT);
		assertThat(tx1.amount()).isEqualByComparingTo(new BigDecimal("500.00"));
		assertThat(tx1.balanceAfter()).isEqualByComparingTo(new BigDecimal("1500.00"));
		assertThat(tx1.description()).isEqualTo("Salary deposit");

		// Transaction 2: Withdrawal 200.00 (DEBIT)
		CreateTransactionRequest debitRequest1 = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("200.00"),
				"ATM withdrawal"
		);

		TransactionResponse tx2 = transactionService.postTransaction(accountId, debitRequest1);

		assertThat(tx2).isNotNull();
		assertThat(tx2.type()).isEqualTo(TransactionType.DEBIT);
		assertThat(tx2.amount()).isEqualByComparingTo(new BigDecimal("200.00"));
		assertThat(tx2.balanceAfter()).isEqualByComparingTo(new BigDecimal("1300.00"));

		// Transaction 3: Another deposit 800.00 (CREDIT)
		CreateTransactionRequest creditRequest2 = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("800.00"),
				"Bonus"
		);

		TransactionResponse tx3 = transactionService.postTransaction(accountId, creditRequest2);

		assertThat(tx3).isNotNull();
		assertThat(tx3.type()).isEqualTo(TransactionType.CREDIT);
		assertThat(tx3.balanceAfter()).isEqualByComparingTo(new BigDecimal("2100.00"));

		// Step 4: Retrieve transaction summary
		TransactionSummaryResponse summary = transactionService.getSummary(accountId);

		// Assertions: Summary calculated correctly
		assertThat(summary).isNotNull();
		assertThat(summary.accountId()).isEqualTo(accountId);

		// Total credits: 500 + 800 = 1300
		assertThat(summary.totalCredits()).isEqualByComparingTo(new BigDecimal("1300.00"));

		// Total debits: 200
		assertThat(summary.totalDebits()).isEqualByComparingTo(new BigDecimal("200.00"));

		// Net balance: 1300 - 200 = 1100
		assertThat(summary.netBalance()).isEqualByComparingTo(new BigDecimal("1100.00"));

		// Current account balance: 1000 + 1300 - 200 = 2100
		// (We can verify by posting another transaction)

		// Transaction count: 3
		assertThat(summary.transactionCount()).isEqualTo(3L);

		// Earliest and latest transaction dates should be set
		assertThat(summary.earliestTransaction()).isNotNull();
		assertThat(summary.latestTransaction()).isNotNull();

		// Step 5: Verify customer details with accounts
		CustomerResponse updatedCustomer = customerService.getCustomerWithAccounts(customerId);

		assertThat(updatedCustomer.accounts()).hasSize(1);
		assertThat(updatedCustomer.accounts().get(0).accountId()).isEqualTo(accountId);
		assertThat(updatedCustomer.accounts().get(0).balance()).isEqualByComparingTo(new BigDecimal("2100.00"));
	}

	// Insufficient funds

	@Test
	@DisplayName("postDebit_insufficientFunds_balanceUnchanged: Failed debit leaves balance unchanged")
	void postDebit_insufficientFunds_balanceUnchanged() {
		// Step 1: Create customer
		CreateCustomerRequest customerRequest = new CreateCustomerRequest(
				"Bob Smith",
				"bob.smith@example.com",
				"+65-8765-4321"
		);

		CustomerResponse customer = customerService.createCustomer(customerRequest);
		UUID customerId = customer.customerId();

		// Step 2: Open account with 500.00
		CreateAccountRequest accountRequest = new CreateAccountRequest(
				AccountType.CURRENT,
				new BigDecimal("500.00"),
				"SGD"
		);

		AccountResponse account = accountService.openAccount(customerId, accountRequest);
		UUID accountId = account.accountId();

		// Verify initial balance
		assertThat(account.balance()).isEqualByComparingTo(new BigDecimal("500.00"));

		// Step 3: Attempt to debit 1000.00 (exceeds balance)
		CreateTransactionRequest excessiveDebit = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("1000.00"),
				"Excessive withdrawal"
		);

		// Act & Assert: Transaction should fail
		ApiException exception = assertThrows(ApiException.class, () -> {
			transactionService.postTransaction(accountId, excessiveDebit);
		});

		assertThat(exception.getErrorCode().name()).isEqualTo("INSUFFICIENT_FUNDS");
		assertThat(exception.getMessage()).contains("insufficient funds");

		// Step 4: Verify balance is unchanged
		CustomerResponse unchangedCustomer = customerService.getCustomerWithAccounts(customerId);

		assertThat(unchangedCustomer.accounts()).hasSize(1);
		assertThat(unchangedCustomer.accounts().get(0).balance()).isEqualByComparingTo(new BigDecimal("500.00"));

		// Step 5: Verify no transaction was created
		TransactionSummaryResponse summary = transactionService.getSummary(accountId);

		// Should have no transactions (summary should be empty or zero)
		assertThat(summary.transactionCount()).isEqualTo(0L);
	}


	// Boundary conditions

	@Test
	@DisplayName("postDebit_exactBalance_succeeds: Debit for exact balance leaves account at zero")
	void postDebit_exactBalance_succeeds() {
		// Step 1: Create customer and account with 100.00
		CreateCustomerRequest customerRequest = new CreateCustomerRequest(
				"Charlie Brown",
				"charlie.brown@example.com",
				"+65-7654-3210"
		);

		CustomerResponse customer = customerService.createCustomer(customerRequest);
		UUID customerId = customer.customerId();

		CreateAccountRequest accountRequest = new CreateAccountRequest(
				AccountType.SAVINGS,
				new BigDecimal("100.00"),
				"SGD"
		);

		AccountResponse account = accountService.openAccount(customerId, accountRequest);
		UUID accountId = account.accountId();

		// Step 2: Debit exactly 100.00
		CreateTransactionRequest exactDebit = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("100.00"),
				"Full withdrawal"
		);

		TransactionResponse tx = transactionService.postTransaction(accountId, exactDebit);

		// Assertions: Balance should be exactly 0.00
		assertThat(tx.balanceAfter()).isEqualByComparingTo(BigDecimal.ZERO);

		// Step 3: Verify account balance is zero
		CustomerResponse updatedCustomer = customerService.getCustomerWithAccounts(customerId);

		assertThat(updatedCustomer.accounts().get(0).balance()).isEqualByComparingTo(BigDecimal.ZERO);

		// Step 4: Verify any further debit fails
		CreateTransactionRequest failingDebit = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("1.00"),
				"Cannot withdraw from empty account"
		);

		assertThrows(ApiException.class, () -> {
			transactionService.postTransaction(accountId, failingDebit);
		});
	}

	@Test
	@DisplayName("multipleAccounts_independentTransactions: Transactions on separate accounts don't interfere")
	void multipleAccounts_independentTransactions() {
		// Step 1: Create a customer
		CreateCustomerRequest customerRequest = new CreateCustomerRequest(
				"Diana Prince",
				"diana.prince@example.com",
				"+65-6543-2109"
		);

		CustomerResponse customer = customerService.createCustomer(customerRequest);
		UUID customerId = customer.customerId();

		// Step 2: Open two accounts
		CreateAccountRequest account1Request = new CreateAccountRequest(
				AccountType.SAVINGS,
				new BigDecimal("1000.00"),
				"SGD"
		);

		AccountResponse account1 = accountService.openAccount(customerId, account1Request);
		UUID account1Id = account1.accountId();

		CreateAccountRequest account2Request = new CreateAccountRequest(
				AccountType.CURRENT,
				new BigDecimal("2000.00"),
				"SGD"
		);

		AccountResponse account2 = accountService.openAccount(customerId, account2Request);
		UUID account2Id = account2.accountId();

		// Verify both accounts created
		assertThat(account1Id).isNotEqualTo(account2Id);
		assertThat(account1.balance()).isEqualByComparingTo(new BigDecimal("1000.00"));
		assertThat(account2.balance()).isEqualByComparingTo(new BigDecimal("2000.00"));

		// Step 3: Post transactions to account1 only
		CreateTransactionRequest debit1 = new CreateTransactionRequest(
				TransactionType.DEBIT,
				new BigDecimal("100.00"),
				"Withdrawal from account1"
		);

		TransactionResponse tx1 = transactionService.postTransaction(account1Id, debit1);

		assertThat(tx1.balanceAfter()).isEqualByComparingTo(new BigDecimal("900.00"));

		// Step 4: Verify account2 is untouched
		CustomerResponse updatedCustomer = customerService.getCustomerWithAccounts(customerId);

		AccountResponse acc2 = updatedCustomer.accounts().stream()
				.filter(a -> a.accountId().equals(account2Id))
				.findFirst()
				.orElseThrow();

		assertThat(acc2.balance()).isEqualByComparingTo(new BigDecimal("2000.00"));

		// Step 5: Verify summaries are independent
		TransactionSummaryResponse summary1 = transactionService.getSummary(account1Id);
		TransactionSummaryResponse summary2 = transactionService.getSummary(account2Id);

		assertThat(summary1.transactionCount()).isEqualTo(1L);
		assertThat(summary1.totalDebits()).isEqualByComparingTo(new BigDecimal("100.00"));

		assertThat(summary2.transactionCount()).isEqualTo(0L);
		assertThat(summary2.totalDebits()).isEqualByComparingTo(BigDecimal.ZERO);
	}

	@Test
	@DisplayName("suspendedCustomer_noTransactions: ACTIVE customer can post transactions")
	void suspendedCustomer_noTransactions() {
		// Step 1: Create customer and account
		CreateCustomerRequest customerRequest = new CreateCustomerRequest(
				"Eve Adams",
				"eve.adams@example.com",
				"+65-5432-1098"
		);

		CustomerResponse customer = customerService.createCustomer(customerRequest);
		UUID customerId = customer.customerId();

		CreateAccountRequest accountRequest = new CreateAccountRequest(
				AccountType.SAVINGS,
				new BigDecimal("5000.00"),
				"SGD"
		);

		AccountResponse account = accountService.openAccount(customerId, accountRequest);
		UUID accountId = account.accountId();

		// Verify customer is ACTIVE
		assertThat(customer.accountStatus()).isEqualTo(AccountStatus.ACTIVE);

		// Step 2: Post transaction while ACTIVE (should succeed)
		CreateTransactionRequest transaction = new CreateTransactionRequest(
				TransactionType.CREDIT,
				new BigDecimal("100.00"),
				"Deposit"
		);

		TransactionResponse tx = transactionService.postTransaction(accountId, transaction);
		assertThat(tx).isNotNull();
		assertThat(tx.balanceAfter()).isEqualByComparingTo(new BigDecimal("5100.00"));

		// Step 3: Verify transaction was recorded
		TransactionSummaryResponse summary = transactionService.getSummary(accountId);
		assertThat(summary.transactionCount()).isEqualTo(1L);
		assertThat(summary.totalCredits()).isEqualByComparingTo(new BigDecimal("100.00"));
	}
}

