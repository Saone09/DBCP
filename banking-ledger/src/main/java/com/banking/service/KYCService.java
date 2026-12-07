package com.banking.service;

import com.banking.model.KYCStatus;
import com.banking.model.KYCApplication;
import com.banking.model.Customer;
import com.banking.repository.KYCApplicationRepository;
import com.banking.repository.CustomerRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KYCService {

    private final KYCApplicationRepository kycRepository;
    private final CustomerRepository customerRepository;

    public KYCService(KYCApplicationRepository kycRepository, CustomerRepository customerRepository) {
        this.kycRepository = kycRepository;
        this.customerRepository = customerRepository;
    }

    /**
     * Submit a KYC application for a customer
     */
    @Transactional
    public KYCApplication submitKYC(Long customerId, String documentsUrl, String notes) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found with id: " + customerId));

        if (customer.getKycStatus() == KYCStatus.APPROVED) {
            throw new IllegalStateException("Customer already has approved KYC");
        }

        KYCApplication kyc = new KYCApplication();
        kyc.setCustomer(customer);
        kyc.setStatus(KYCStatus.PENDING);
        kyc.setDocumentsUrl(documentsUrl);
        kyc.setNotes(notes);
        kyc.setSubmittedAt(LocalDateTime.now());

        KYCApplication saved = kycRepository.save(kyc);

        // Update customer KYC status
        customer.setKycStatus(KYCStatus.PENDING);
        customerRepository.save(customer);

        return saved;
    }

    /**
     * Review a KYC application (approve or reject)
     */
    @Transactional
    public KYCApplication reviewKYC(Long kycId, boolean approve, String reviewedBy) {
        KYCApplication kyc = kycRepository.findById(kycId)
                .orElseThrow(() -> new EntityNotFoundException("KYC application not found with id: " + kycId));

        if (kyc.getStatus() != KYCStatus.PENDING) {
            throw new IllegalStateException("KYC application is not in pending state");
        }

        if (approve) {
            kyc.setStatus(KYCStatus.APPROVED);
            kyc.setReviewedAt(LocalDateTime.now());
            kyc.setReviewedBy(reviewedBy);
        } else {
            kyc.setStatus(KYCStatus.REJECTED);
            kyc.setReviewedAt(LocalDateTime.now());
            kyc.setReviewedBy(reviewedBy);
        }

        KYCApplication saved = kycRepository.save(kyc);

        // Update customer KYC status
        Customer customer = customerRepository.findById(kyc.getCustomer().getCustomerId())
                .orElseThrow(() -> new EntityNotFoundException("Customer not found"));
        customer.setKycStatus(kyc.getStatus());
        customerRepository.save(customer);

        return saved;
    }

    /**
     * Get KYC application by ID
     */
    public KYCApplication getKYCApplication(Long kycId) {
        return kycRepository.findById(kycId)
                .orElseThrow(() -> new EntityNotFoundException("KYC application not found with id: " + kycId));
    }

    /**
     * Check if customer KYC is approved
     */
    public boolean isKycApproved(Long customerId) {
        Customer customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new EntityNotFoundException("Customer not found with id: " + customerId));
        return customer.getKycStatus() == KYCStatus.APPROVED;
    }
}