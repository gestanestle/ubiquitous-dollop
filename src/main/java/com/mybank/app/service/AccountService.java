package com.mybank.app.service;

import com.mybank.app.dto.AccountResponse;
import com.mybank.app.dto.CreateAccountRequest;
import com.mybank.app.entity.Account;
import com.mybank.app.entity.Customer;
import com.mybank.app.exception.ApiException;
import com.mybank.app.constant.ErrorCode;
import com.mybank.app.repository.AccountRepository;
import com.mybank.app.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AccountService {

    private final AccountRepository accountRepository;
    private final CustomerRepository customerRepository;

    @Transactional
    public AccountResponse openAccount(UUID customerId, CreateAccountRequest request) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found: " + customerId));

        Account account = Account.builder()
                .customer(customer)
                .accountType(request.accountType())
                .balance(request.initialBalance() != null ? request.initialBalance() : BigDecimal.ZERO)
                .currency(request.currency() != null && !request.currency().isBlank()
                        ? request.currency()
                        : "SGD")
                .build();

        Account saved = accountRepository.save(account);
        return toResponse(saved);
    }

    private AccountResponse toResponse(Account account) {
        return new AccountResponse(
                account.getAccountId(),
                account.getCustomer().getCustomerId(),
                account.getAccountType(),
                account.getBalance(),
                account.getCurrency(),
                account.getCreatedAt()
        );
    }
}