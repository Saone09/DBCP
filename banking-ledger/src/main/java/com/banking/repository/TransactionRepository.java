package com.banking.repository;

import com.banking.model.Transaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    @Query("SELECT t FROM Transaction t WHERE t.idempotencyKey = :idempotencyKey")
    Optional<Transaction> findByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    @Query("SELECT t FROM Transaction t WHERE t.fromAccount.id = :accountId")
    java.util.List<Transaction> findByFromAccountId(@Param("accountId") Long accountId);

    @Query("SELECT t FROM Transaction t WHERE t.toAccount.id = :accountId")
    java.util.List<Transaction> findByToAccountId(@Param("accountId") Long accountId);

    @Query("SELECT t FROM Transaction t WHERE t.status = :status")
    java.util.List<Transaction> findByStatus(@Param("status") TransactionStatus status);
}