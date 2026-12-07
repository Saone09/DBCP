package com.banking.service;

import com.banking.model.Transaction;
import org.apache.kafka.core.KafkaTemplate;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Optional;

@Service
public class KafkaProducerService {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    private static final String TOPIC_TRANSFER_COMPLETED = "transfer-completed";

    /**
     * Publish a transfer completed event to Kafka
     */
    @Transactional
    public void publishTransferCompleted(Transaction transaction) {
        String message = String.format(
                "{\"transactionId\": \"%d\", \"fromAccountId\": %d, \"toAccountId\": %d, \"amount\": %d, \"status\": \"%s\", \"idempotencyKey\": \"%s\"}",
                transaction.getTransactionId(),
                transaction.getFromAccount() != null ? transaction.getFromAccount().getAccountId() : 0,
                transaction.getToAccount() != null ? transaction.getToAccount().getAccountId() : 0,
                transaction.getAmount(),
                transaction.getStatus(),
                transaction.getIdempotencyKey()
        );

        kafkaTemplate.send(TOPIC_TRANSFER_COMPLETED,
                String.valueOf(transaction.getTransactionId()),
                message);
    }

    /**
     * Publish a KYC status change event to Kafka
     */
    @Transactional
    public void publishKycStatusChanged(KYCApplication kycApplication) {
        String message = String.format(
                "{\"kycId\": %d, \"customerId\": %d, \"status\": \"%s\", \"reviewedBy\": \"%s\"}",
                kycApplication.getKycId(),
                kycApplication.getCustomer().getCustomerId(),
                kycApplication.getStatus(),
                kycApplication.getReviewedBy()
        );

        kafkaTemplate.send("kyc-status-changed",
                String.valueOf(kycApplication.getKycId()),
                message);
    }
}