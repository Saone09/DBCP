package com.banking.controller;

import com.banking.model.*;
import com.banking.model.enums.TransactionStatus;
import com.banking.repository.AccountRepository;
import com.banking.repository.TransactionRepository;
import com.banking.service.TransferService;
import jakarta.validation.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    @Autowired
    private TransferService transferService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<TransactionDTO> createTransfer(
            @RequestParam("fromAccountId") Long fromAccountId,
            @RequestParam("toAccountId") Long toAccountId,
            @RequestParam("amount") Long amount,
            @RequestParam(value = "idempotencyKey", required = false) String idempotencyKey,
            @RequestParam(value = "validateKYC", required = false, defaultValue = "true") boolean validateKYC) {

        // Validate accounts exist
        if (!accountRepository.existsById(fromAccountId)) {
            return ResponseEntity.badRequest()
                    .body(null); // Would use proper error handling
        }
        if (!accountRepository.existsById(toAccountId)) {
            return ResponseEntity.badRequest()
                    .body(null);
        }

        // Execute transfer
        Transaction transaction = transferService.transfer(fromAccountId, toAccountId, amount, idempotencyKey);

        TransactionDTO dto = new TransactionDTO(transaction);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @GetMapping("/{id}")
    public ResponseEntity<TransactionDTO> getTransaction(@PathVariable Long id) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Transaction not found with id: " + id));
        return ResponseEntity.ok(new TransactionDTO(transaction));
    }

    @GetMapping("/from/{accountId}")
    public ResponseEntity<List<TransactionDTO>> getTransactionsFromAccount(@PathVariable Long accountId) {
        List<Transaction> transactions = transactionRepository.findByFromAccountId(accountId);
        List<TransactionDTO> dtos = transactions.stream()
                .map(TransactionDTO::new)
                .collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/to/{accountId}")
    public ResponseEntity<List<TransactionDTO>> getTransactionsToAccount(@PathVariable Long accountId) {
        List<Transaction> transactions = transactionRepository.findByToAccountId(accountId);
        List<TransactionDTO> dtos = transactions.stream()
                .map(TransactionDTO::new)
                .collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<TransactionDTO>> getTransactionsByStatus(@PathVariable TransactionStatus status) {
        List<Transaction> transactions = transactionRepository.findByStatus(status);
        List<TransactionDTO> dtos = transactions.stream()
                .map(TransactionDTO::new)
                .collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @PostMapping("/validate-idempotency")
    public ResponseEntity<Boolean> validateIdempotency(@RequestParam("idempotencyKey") String idempotencyKey) {
        boolean exists = transactionRepository.existsByIdempotencyKey(idempotencyKey);
        return ResponseEntity.ok(exists);
    }
}