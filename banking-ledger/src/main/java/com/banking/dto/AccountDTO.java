package com.banking.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class AccountDTO {
    private Long accountId;
    private String accountNumber;
    private String accountType;
    private Long balance;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public AccountDTO() {
    }

    public AccountDTO(Account account) {
        this.accountId = account.getAccountId();
        this.accountNumber = account.getAccountNumber();
        this.accountType = account.getAccountType().toString();
        this.balance = account.getBalance();
        this.status = account.getStatus();
        this.createdAt = account.getCreatedAt();
        this.updatedAt = account.getUpdatedAt();
    }
}