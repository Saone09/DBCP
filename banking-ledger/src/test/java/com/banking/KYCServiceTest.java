package com.banking.service;

import com.banking.model.*;
import com.banking.model.enums.KYCStatus;
import com.banking.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.*;
import org.springframework.test.context.junit.jupiter.*;

import static org.assertj.core.api.Assertions.*;

@ExtendWith(SpringExtension.class)
@SpringBootTest
public class KYCServiceTest {

    @Autowired
    private KYCService kycService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private KYCApplicationRepository kycRepository;

    private Customer testCustomer;

    @BeforeEach
    public void setUp() {
        testCustomer = new Customer("John", "Doe", "john.doe@example.com");
        customerRepository.save(testCustomer);
    }

    @Test
    @DisplayName("Test KYC submission")
    public void testSubmitKYC() {
        // Given
        String documentsUrl = "https://example.com/docs/john-doe";
        String notes = "Customer provided ID and proof of address";

        // When
        KYCApplication kyc = kycService.submitKYC(testCustomer.getCustomerId(), documentsUrl, notes);

        // Then
        assertThat(kyc).isNotNull();
        assertThat(kyc.getStatus()).isEqualTo(KYCStatus.PENDING);
        assertThat(kyc.getCustomer().getCustomerId()).isEqual(testCustomer.getCustomerId());
        assertThat(kyc.getDocumentsUrl()).isEqualTo(documentsUrl);
        assertThat(kyc.getNotes()).isEqualTo(notes);

        // Check customer KYC status was updated
        Customer updatedCustomer = customerRepository.findById(testCustomer.getCustomerId()).get();
        assertThat(updatedCustomer.getKycStatus()).isEqualTo(KYCStatus.PENDING);
    }

    @Test
    @DisplayName("Test KYC approval")
    public void testApproveKYC() {
        // Given - First submit KYC
        KYCApplication kyc = kycService.submitKYC(testCustomer.getCustomerId(),
                "https://example.com/docs/john-doe", "Notes");

        // When - Approve KYC
        KYCApplication approvedKyc = kycService.reviewKYC(kyc.getKycId(), true, "admin_user");

        // Then
        assertThat(approvedKyc.getStatus()).isEqualTo(KYCStatus.APPROVED);
        assertThat(approvedKyc.getReviewedBy()).isEqualTo("admin_user");
        assertThat(approvedKyc.getReviewedAt()).isNotNull();

        // Check customer KYC status was updated
        Customer updatedCustomer = customerRepository.findById(testCustomer.getCustomerId()).get();
        assertThat(updatedCustomer.getKycStatus()).isEqualTo(KYCStatus.APPROVED);
    }

    @Test
    @DisplayName("Test KYC rejection")
    public void testRejectKYC() {
        // Given - First submit KYC
        KYCApplication kyc = kycService.submitKYC(testCustomer.getCustomerId(),
                "https://example.com/docs/john-doe", "Notes");

        // When - Reject KYC
        KYCApplication rejectedKyc = kycService.reviewKYC(kyc.getKycId(), false, "admin_user");

        // Then
        assertThat(rejectedKyc.getStatus()).isEqualTo(KYCStatus.REJECTED);
        assertThat(rejectedKyc.getReviewedBy()).isEqualTo("admin_user");

        // Check customer KYC status was updated
        Customer updatedCustomer = customerRepository.findById(testCustomer.getCustomerId()).get();
        assertThat(updatedCustomer.getKycStatus()).isEqualTo(KYCStatus.REJECTED);
    }

    @Test
    @DisplayName("Test KYC cannot be reviewed twice")
    public void testKycCannotBeReviewedTwice() {
        // Given - Submit KYC
        KYCApplication kyc = kycService.submitKYC(testCustomer.getCustomerId(),
                "https://example.com/docs/john-doe", "Notes");

        // When - Try to approve first time
        kycService.reviewKYC(kyc.getKycId(), true, "admin_user");

        // Then - Try to approve again should fail
        Assertions.assertThrows(IllegalStateException.class, () -> {
            kycService.reviewKYC(kyc.getKycId(), true, "admin_user");
        });
    }

    @Test
    @DisplayName("Test KYC only allows valid transitions")
    public void testKycValidTransitions() {
        // Given - Submit KYC
        KYCApplication kyc = kycService.submitKYC(testCustomer.getCustomerId(),
                "https://example.com/docs/john-doe", "Notes");

        // When/Then - PENDING -> APPROVED is valid
        kycService.reviewKYC(kyc.getKycId(), true, "admin_user");
        assertThat(kyc.getStatus()).isEqualTo(KYCStatus.APPROVED);

        // When/Then - APPROVED -> REJECTED should not be valid (already approved)
        Assertions.assertThrows(IllegalStateException.class, () -> {
            kycService.reviewKYC(kyc.getKycId(), false, "admin_user");
        });
    }

    @Test
    @DisplayName("Test KYC only approved customers can perform operations")
    public void testOnlyApprovedKycCustomers() {
        // Given - Customer with PENDING KYC
        kycService.submitKYC(testCustomer.getCustomerId(),
                "https://example.com/docs/john-doe", "Notes");

        // Then - Should not be approved yet
        boolean isApproved = kycService.isKycApproved(testCustomer.getCustomerId());
        assertThat(isApproved).isFalse();

        // When - Approve KYC
        kycService.reviewKYC(kyc.getKycId(), true, "admin_user");

        // Then - Should now be approved
        isApproved = kycService.isKycApproved(testCustomer.getCustomerId());
        assertThat(isApproved).isTrue();
    }
}