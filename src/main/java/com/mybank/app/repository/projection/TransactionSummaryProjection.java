package com.mybank.app.repository.projection;


import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Closed (interface-based) Spring Data projection for the account summary
 * aggregate query. Getter names must match the JPQL result aliases exactly
 * — Spring Data proxies this interface directly off the query result, so no
 * entity rows are ever hydrated and no Java-side summing happens.
 */
    public interface TransactionSummaryProjection {

    BigDecimal getTotalCredits();

    BigDecimal getTotalDebits();

    Long getTransactionCount();

    LocalDateTime getEarliestTransaction();

    LocalDateTime getLatestTransaction();
}