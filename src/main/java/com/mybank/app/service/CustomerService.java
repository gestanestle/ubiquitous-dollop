package com.mybank.app.service;

import com.mybank.app.constant.AccountStatus;
import com.mybank.app.constant.ErrorCode;
import com.mybank.app.dto.AccountResponse;
import com.mybank.app.dto.CreateCustomerRequest;
import com.mybank.app.dto.CustomerResponse;
import com.mybank.app.entity.Account;
import com.mybank.app.entity.Customer;
import com.mybank.app.exception.ApiException;
import com.mybank.app.repository.CustomerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;

    @Transactional
    public CustomerResponse createCustomer(CreateCustomerRequest request) {
        if (customerRepository.existsByEmail(request.email())) {
            throw new ApiException(
                    ErrorCode.DUPLICATE_EMAIL,
                    "Customer with email " + request.email() + " already exists",
                    Map.of("email", "already registered")
            );
        }

        Customer customer = Customer.builder()
                .fullName(request.fullName())
                .email(request.email())
                .phoneNumber(request.phoneNumber())
                .accountStatus(AccountStatus.ACTIVE) // never accepted from the client
                .build();

        Customer saved = customerRepository.save(customer);
        return toResponse(saved);
    }

    public CustomerResponse getCustomerWithAccounts(UUID customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found: " + customerId));
        return toResponse(customer);
    }

    private CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
                customer.getCustomerId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhoneNumber(),
                customer.getAccountStatus(),
                customer.getCreatedAt(),
                customer.getAccounts().stream().map(this::toAccountResponse).toList()
        );
    }

    private AccountResponse toAccountResponse(Account account) {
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