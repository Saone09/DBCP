package com.banking.repository;

import com.banking.model.LedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    @Query("SELECT le FROM LedgerEntry le WHERE le.transaction.id = :transactionId")
    Optional<LedgerEntry> findByTransactionId(@Param("transactionId") Long transactionId);

    @Query("SELECT le FROM LedgerEntry le WHERE le.debitAccount.id = :accountId")
    List<LedgerEntry> findDebitsByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT le FROM LedgerEntry le WHERE le.creditAccount.id = :accountId")
    List<LedgerEntry> findCreditsByAccountId(@Param("accountId") Long accountId);

    @Query("SELECT le FROM LedgerEntry le WHERE le.createdAt >= :startDate AND le.createdAt <= :endDate")
    List<LedgerEntry> findByDateRange(@Param("startDate") LocalDateTime startDate, @Param("endDate") LocalDateTime endDate);
}