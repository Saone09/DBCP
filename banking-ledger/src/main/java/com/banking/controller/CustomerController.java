package com.banking.controller;

import com.banking.model.enums.KYCStatus;
import com.banking.model.Customer;
import com.banking.repository.CustomerRepository;
import com.banking.service.KYCService;
import com.banking.dto.CustomerDTO;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private KYCService kycService;

    @GetMapping
    public ResponseEntity<List<CustomerDTO>> getAllCustomers() {
        List<Customer> customers = customerRepository.findAll();
        List<CustomerDTO> dtos = customers.stream()
                .map(CustomerDTO::new)
                .collect(java.util.stream.Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/{id}")
    public ResponseEntity<CustomerDTO> getCustomerById(@PathVariable Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Customer not found with id: " + id));
        return ResponseEntity.ok(new CustomerDTO(customer));
    }

    @GetMapping("/email/{email}")
    public ResponseEntity<CustomerDTO> getCustomerByEmail(@PathVariable String email) {
        Customer customer = customerRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Customer not found with email: " + email));
        return ResponseEntity.ok(new CustomerDTO(customer));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerDTO createCustomer(@Valid @RequestBody Customer customer) {
        return new CustomerDTO(customerRepository.save(customer));
    }

    @PostMapping("/{customerId}/kyc")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<KYCApplication> submitKYC(
            @PathVariable Long customerId,
            @RequestParam("documentsUrl") String documentsUrl,
            @RequestParam(value = "notes", required = false) String notes) {
        KYCApplication kyc = kycService.submitKYC(customerId, documentsUrl, notes);
        return ResponseEntity.status(HttpStatus.CREATED).body(kyc);
    }

    @PostMapping("/{kycId}/review")
    public ResponseEntity<KYCApplication> reviewKYC(
            @PathVariable Long kycId,
            @RequestParam boolean approve,
            @RequestParam("reviewedBy") String reviewedBy) {
        KYCApplication kyc = kycService.reviewKYC(kycId, approve, reviewedBy);
        return ResponseEntity.ok(kyc);
    }

    @GetMapping("/{customerId}/kyc/approved")
    public ResponseBoolean isKycApproved(@PathVariable Long customerId) {
        boolean approved = kycService.isKycApproved(customerId);
        return ResponseEntity.ok(new ResponseBoolean(approved));
    }

    // Inner class for response
    static class ResponseBoolean {
        private boolean approved;

        ResponseBoolean(boolean approved) {
            this.approved = approved;
        }

        public boolean isApproved() {
            return approved;
        }

        public void setApproved(boolean approved) {
            this.approved = approved;
        }
    }
}