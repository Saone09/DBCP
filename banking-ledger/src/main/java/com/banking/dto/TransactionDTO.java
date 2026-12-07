package com.banking.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class TransactionDTO {
    private Long transactionId;
    private String idempotencyKey;
    private Long fromAccountId;
    private Long toAccountId;
    private Long amount;
    private TransactionStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;

    public TransactionDTO() {
    }

    public TransactionDTO(Transaction transaction) {
        this.transactionId = transaction.getTransactionId();
        this.idempotencyKey = transaction.getIdempotencyKey();
        this.fromAccountId = transaction.getFromAccount() != null ? transaction.getFromAccount().getAccountId() : null;
        this.toAccountId = transaction.getToAccount() != null ? transaction.getToAccount().getAccountId() : null;
        this.amount = transaction.getAmount();
        this.status = transaction.getStatus();
        this.createdAt = transaction.getCreatedAt();
        this.completedAt = transaction.getCompletedAt();
    }
}