package com.mybank.app.service;

import com.mybank.app.dto.CreateTransactionRequest;
import com.mybank.app.dto.PagedResponse;
import com.mybank.app.dto.TransactionResponse;
import com.mybank.app.dto.TransactionSummaryResponse;
import com.mybank.app.entity.Account;
import com.mybank.app.entity.Customer;
import com.mybank.app.entity.Transaction;
import com.mybank.app.constant.AccountStatus;
import com.mybank.app.constant.TransactionType;
import com.mybank.app.constant.ErrorCode;
import com.mybank.app.exception.ApiException;
import com.mybank.app.repository.AccountRepository;
import com.mybank.app.repository.TransactionRepository;
import com.mybank.app.repository.projection.TransactionSummaryProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TransactionService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;

    @Transactional
    public TransactionResponse postTransaction(UUID accountId, CreateTransactionRequest request) {
        return postTransaction(accountId, request, null);
    }

    @Transactional
    public TransactionResponse postTransaction(UUID accountId, CreateTransactionRequest request, String idempotencyKey) {
        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        if (normalizedKey != null) {
            var existing = transactionRepository.findByAccountAccountIdAndIdempotencyKey(accountId, normalizedKey);
            if (existing.isPresent()) {
                Transaction existingTx = existing.get();
                if (!matchesRequest(existingTx, request)) {
                    throw new ApiException(
                            ErrorCode.IDEMPOTENCY_KEY_CONFLICT,
                            "Idempotency-Key was already used with a different request payload"
                    );
                }
                return toResponse(existingTx);
            }
        }

        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Account not found: " + accountId));

        Customer customer = account.getCustomer();
        if (customer.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(
                    ErrorCode.CUSTOMER_NOT_ACTIVE,
                    "Customer " + customer.getCustomerId() + " has status " + customer.getAccountStatus()
                            + " — new transactions are not permitted"
            );
        }

        BigDecimal newBalance = switch (request.type()) {
            case CREDIT -> account.getBalance().add(request.amount());
            case DEBIT -> {
                BigDecimal candidate = account.getBalance().subtract(request.amount());
                if (candidate.compareTo(BigDecimal.ZERO) < 0) {
                    throw new ApiException(
                            ErrorCode.INSUFFICIENT_FUNDS,
                            "Account " + accountId + " has insufficient funds: balance " + account.getBalance()
                                    + " cannot cover a debit of " + request.amount()
                    );
                }
                yield candidate;
            }
        };

        account.setBalance(newBalance);
        accountRepository.save(account);

        Transaction transaction = Transaction.builder()
                .account(account)
                .type(request.type())
                .amount(request.amount())
                .description(request.description())
                .idempotencyKey(normalizedKey)
                .balanceAfter(newBalance) // always server-calculated, never taken from the request
                .build();

        Transaction saved = transactionRepository.save(transaction);
        return toResponse(saved);
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null) {
            return null;
        }
        String trimmed = idempotencyKey.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private boolean matchesRequest(Transaction existingTx, CreateTransactionRequest request) {
        return existingTx.getType() == request.type()
                && existingTx.getAmount().compareTo(request.amount()) == 0
                && Objects.equals(existingTx.getDescription(), request.description());
    }


    public PagedResponse<TransactionResponse> listTransactions(
            UUID accountId, LocalDateTime from, LocalDateTime to, TransactionType type, int page, int size) {

        if (!accountRepository.existsById(accountId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Account not found: " + accountId);
        }

        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by("transactionDate").descending());

        var resultPage = transactionRepository.findByAccountWithFilters(accountId, from, to, type, pageable);
        return PagedResponse.from(resultPage, this::toResponse);
    }

    public TransactionSummaryResponse getSummary(UUID accountId) {
        if (!accountRepository.existsById(accountId)) {
            throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Account not found: " + accountId);
        }

        TransactionSummaryProjection summary = transactionRepository.getSummaryByAccountId(accountId);

        return new TransactionSummaryResponse(
                accountId,
                summary.getTotalCredits(),
                summary.getTotalDebits(),
                summary.getTotalCredits().subtract(summary.getTotalDebits()),
                summary.getTransactionCount(),
                summary.getEarliestTransaction(),
                summary.getLatestTransaction()
        );
    }

    private TransactionResponse toResponse(Transaction transaction) {
        return new TransactionResponse(
                transaction.getTransactionId(),
                transaction.getAccount().getAccountId(),
                transaction.getType(),
                transaction.getAmount(),
                transaction.getDescription(),
                transaction.getBalanceAfter(),
                transaction.getTransactionDate()
        );
    }
}