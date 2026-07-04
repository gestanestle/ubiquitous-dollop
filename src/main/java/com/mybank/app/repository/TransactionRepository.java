package com.mybank.app.repository;

import com.mybank.app.constant.TransactionType;
import com.mybank.app.entity.Transaction;
import com.mybank.app.repository.projection.TransactionSummaryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    Optional<Transaction> findByAccountAccountIdAndIdempotencyKey(UUID accountId, String idempotencyKey);

    @Query("""
            SELECT t FROM Transaction t
            WHERE t.account.accountId = :accountId
            AND (:from IS NULL OR t.transactionDate >= :from)
            AND (:to IS NULL OR t.transactionDate <= :to)
            AND (:type IS NULL OR t.type = :type)
            """)
    Page<Transaction> findByAccountWithFilters(
            @Param("accountId") UUID accountId,
            @Param("from") LocalDateTime from,
            @Param("to") LocalDateTime to,
            @Param("type") TransactionType type,
            Pageable pageable);

    @Query("""
            SELECT
                COALESCE(SUM(CASE WHEN t.type = 'CREDIT' THEN t.amount ELSE 0 END), 0) AS totalCredits,
                COALESCE(SUM(CASE WHEN t.type = 'DEBIT' THEN t.amount ELSE 0 END), 0) AS totalDebits,
                COUNT(t) AS transactionCount,
                MIN(t.transactionDate) AS earliestTransaction,
                MAX(t.transactionDate) AS latestTransaction
            FROM Transaction t
            WHERE t.account.accountId = :accountId
            """)
    TransactionSummaryProjection getSummaryByAccountId(@Param("accountId") UUID accountId);
}