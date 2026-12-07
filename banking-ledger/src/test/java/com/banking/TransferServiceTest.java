package com.banking.service;

import com.banking.model.*;
import com.banking.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.*;
import org.springframework.test.context.junit.jupiter.*;

import java.math.BigDecimal;
import java.time.*;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@SpringBootTest
public class TransferServiceTest {

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private CustomerRepository customerRepository;

    private Account fromAccount;
    private Account toAccount;

    @BeforeEach
    public void setUp() {
        // Create test customers
        Customer fromCustomer = new Customer("Alice", "Smith", "alice@example.com");
        Customer toCustomer = new Customer("Bob", "Johnson", "bob@example.com");
        customerRepository.save(fromCustomer);
        customerRepository.save(toCustomer);

        // Create test accounts
        fromAccount = new Account(fromCustomer, AccountType.CHECKING);
        toAccount = new Account(toCustomer, AccountType.CHECKING);
        accountRepository.save(fromAccount);
        accountRepository.save(toAccount);

        // Initialize balances
        fromAccount.setBalance(1000L);
        toAccount.setBalance(500L);
        accountRepository.save(fromAccount);
        accountRepository.save(toAccount);
    }

    @Test
    @DisplayName("Test successful transfer with double-entry bookkeeping")
    public void testSuccessfulTransfer() {
        // Given
        String idempotencyKey = "test-transfer-001";

        // When
        Transaction transaction = transferService.transfer(
                fromAccount.getAccountId(),
                toAccount.getAccountId(),
                200L,
                idempotencyKey
        );

        // Then
        assertThat(transaction).isNotNull();
        assertThat(transaction.getStatus()).isEqualTo(TransactionStatus.COMPLETED);

        // Check balances
        Account updatedFrom = accountRepository.findById(fromAccount.getAccountId()).get();
        Account updatedTo = accountRepository.findById(toAccount.getAccountId()).get();

        assertThat(updatedFrom.getBalance()).isEqualTo(800L); // 1000 - 200
        assertThat(updatedTo.getBalance()).isEqualTo(700L);   // 500 + 200

        // Check ledger entries - double-entry: one DEBIT, one CREDIT with same amount
        java.util.List<LedgerEntry> entries = ledgerEntryRepository.findByTransactionId(transaction.getTransactionId());
        assertThat(entries).hasSize(2); // One debit, one credit

        // Find the DEBIT entry (money going out from source)
        LedgerEntry debitEntry = entries.stream()
                .filter(e -> e.getEntryType() == EntryType.DEBIT)
                .findFirst()
                .orElseThrow();

        // Find the CREDIT entry (money coming in to destination)
        LedgerEntry creditEntry = entries.stream()
                .filter(e -> e.getEntryType() == EntryType.CREDIT)
                .findFirst()
                .orElseThrow();

        // Both should have the same amount
        assertThat(debitEntry.getAmount()).isEqualTo(creditEntry.getAmount());
        assertThat(debitEntry.getAmount()).isEqualTo(200L);

        // Verify double-entry integrity: debit + credit = 0 when considering direction
        // DEBIT from source means -200, CREDIT to destination means +200
        // Net effect: -200 + 200 = 0 (balanced)
    }

    @Test
    @DisplayName("Test idempotency - retry should not double-charge")
    public void testIdempotency() {
        // Given
        String idempotencyKey = "test-idempotency-001";

        // When - First transfer
        Transaction firstTx = transferService.transfer(
                fromAccount.getAccountId(),
                toAccount.getAccountId(),
                100L,
                idempotencyKey
        );

        // Then - Second transfer with same idempotency key should return the same transaction
        Transaction secondTx = transferService.transfer(
                fromAccount.getAccountId(),
                toAccount.getAccountId(),
                100L,
                idempotencyKey
        );

        // Then
        assertThat(secondTx.getTransactionId()).isEqualTo(firstTx.getTransactionId());
        assertThat(secondTx.getStatus()).isEqualTo(TransactionStatus.COMPLETED);

        // Balance should not change from the first transfer
        Account updatedFrom = accountRepository.findById(fromAccount.getAccountId()).get();
        assertThat(updatedFrom.getBalance()).isEqualTo(900L); // 1000 - 100 (not -200)
    }

    @Test
    @DisplayName("Test insufficient balance")
    public void testInsufficientBalance() {
        // Given
        String idempotencyKey = "test-insufficient-001";

        // When - Try to transfer more than available
        Assertions.assertThrows(IllegalStateException.class, () -> {
            transferService.transfer(
                    fromAccount.getAccountId(),
                    toAccount.getAccountId(),
                    9999L, // More than the 1000 available
                    idempotencyKey
            );
        });

        // Then - Balance should remain unchanged
        Account updatedFrom = accountRepository.findById(fromAccount.getAccountId()).get();
        assertThat(updatedFrom.getBalance()).isEqualTo(1000L);
    }

    @Test
    @DisplayName("Test transfer to non-existent account")
    public void testNonExistentToAccount() {
        // When - Transfer to account that doesn't exist
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            transferService.transfer(
                    fromAccount.getAccountId(),
                    9999L, // Non-existent account
                    100L,
                    "test-nonexistent-001"
            );
        });
    }

    @Test
    @DisplayName("Test transfer from non-existent account")
    public void testNonExistentFromAccount() {
        // When - Transfer from account that doesn't exist
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            transferService.transfer(
                    9999L, // Non-existent account
                    toAccount.getAccountId(),
                    100L,
                    "test-nonexistent-from-001"
            );
        });
    }

    @Test
    @DisplayName("Test transfer of zero or negative amount")
    public void testInvalidAmount() {
        // When - Try to transfer zero or negative amount
        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            transferService.transfer(
                    fromAccount.getAccountId(),
                    toAccount.getAccountId(),
                    0L,
                    "test-zero-amount-001"
            );
        });

        Assertions.assertThrows(IllegalArgumentException.class, () -> {
            transferService.transfer(
                    fromAccount.getAccountId(),
                    toAccount.getAccountId(),
                    -100L,
                    "test-negative-amount-001"
            );
        });
    }

    @Test
    @DisplayName("Test concurrent transfers")
    public void testConcurrentTransfers() throws InterruptedException {
        // Given
        String idempotencyKey1 = "test-concurrent-001";
        String idempotencyKey2 = "test-concurrent-002";

        // When - Run multiple transfers concurrently
        Thread t1 = new Thread(() -> {
            transferService.transfer(fromAccount.getAccountId(), toAccount.getAccountId(), 100L, idempotencyKey1);
        });

        Thread t2 = new Thread(() -> {
            transferService.transfer(fromAccount.getAccountId(), toAccount.getAccountId(), 100L, idempotencyKey2);
        });

        t1.start();
        t2.start();
        t1.join();
        t2.join();

        // Then - Balances should be consistent (could be 800, 700 or 700, 800 depending on order)
        Account updatedFrom = accountRepository.findById(fromAccount.getAccountId()).get();
        Account updatedTo = accountRepository.findById(toAccount.getAccountId()).get();

        // Total balance should be conserved: 1000 + 500 = 1500
        assertThat(updatedFrom.getBalance() + updatedTo.getBalance()).isEqualTo(1500L);
    }
}