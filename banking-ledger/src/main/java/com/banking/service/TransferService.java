package com.banking.service;

import com.banking.model.*;
import com.banking.repository.AccountRepository;
import com.banking.repository.LedgerEntryRepository;
import com.banking.repository.TransactionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final EntityManager entityManager;

    public TransferService(AccountRepository accountRepository,
                           TransactionRepository transactionRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           EntityManager entityManager) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.entityManager = entityManager;
    }

    /**
     * Execute a money transfer with double-entry bookkeeping.
     * This method is atomic - either the entire transfer succeeds or none of it does.
     * Idempotency key prevents double-charging on retry.
     *
     * @param fromAccountId     The source account
     * @param toAccountId       The destination account
     * @param amount            The amount to transfer (in cents/minor units)
     * @param idempotencyKey    Unique key to prevent duplicate transfers
     * @return The created transaction
     */
    @Transactional
    public Transaction transfer(Long fromAccountId, Long toAccountId, Long amount, String idempotencyKey) {
        // Validate idempotency key
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            idempotencyKey = UUID.randomUUID().toString();
        }

        // Check for existing transaction with same idempotency key (replay protection)
        if (idempotencyKey != null) {
            Optional<Transaction> existingTx = transactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existingTx.isPresent()) {
                // Return the existing completed transaction
                if (existingTx.get().getStatus() == TransactionStatus.COMPLETED) {
                    return existingTx.get();
                }
                // If previous transaction failed, we could either throw or allow retry
                // For safety, we'll allow retry but create a new transaction
            }
        }

        // Lock accounts for update to prevent race conditions
        Account fromAccount = accountRepository.findByIdWithLock(fromAccountId)
                .orElseThrow(() -> new IllegalArgumentException("From account not found: " + fromAccountId));
        Account toAccount = accountRepository.findByIdWithLock(toAccountId)
                .orElseThrow(() -> new IllegalArgumentException("To account not found: " + toAccountId));

        // Validate amount is positive
        if (amount <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }

        // Validate sender has sufficient balance
        if (fromAccount.getBalance() < amount) {
            throw new IllegalStateException("Insufficient balance in source account. Available: " + fromAccount.getBalance());
        }

        // Begin database transaction
        entityManager.getTransaction().begin();

        try {
            // Create the transaction record
            Transaction transaction = new Transaction(fromAccount, toAccount, amount, idempotencyKey);
            transaction = transactionRepository.save(transaction);

            // Update account balances
            fromAccount.withdraw(amount);
            toAccount.deposit(amount);

            // Save updated accounts
            accountRepository.save(fromAccount);
            accountRepository.save(toAccount);

            // Create double-entry ledger entries
            // DEBIT fromAccount, CREDIT toAccount with same amount
            LedgerEntry debitEntry = new LedgerEntry(transaction, fromAccount, toAccount, amount, EntryType.DEBIT);
            LedgerEntry creditEntry = new LedgerEntry(transaction, fromAccount, toAccount, amount, EntryType.CREDIT);

            // Save ledger entries
            ledgerEntryRepository.save(debitEntry);
            ledgerEntryRepository.save(creditEntry);

            // Mark transaction as completed
            transaction.complete();

            // Save updated transaction
            transactionRepository.save(transaction);

            entityManager.getTransaction().commit();

            return transaction;
        } catch (Exception e) {
            entityManager.getTransaction().rollback();
            throw new RuntimeException("Transfer failed: " + e.getMessage(), e);
        }
    }

    /**
     * Get transaction by ID
     */
    public Transaction getTransaction(Long transactionId) {
        return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found: " + transactionId));
    }

    /**
     * Check if a transaction exists with the given idempotency key (for retry protection)
     */
    public boolean existsByIdempotencyKey(String idempotencyKey) {
        return transactionRepository.existsByIdempotencyKey(idempotencyKey);
    }
}