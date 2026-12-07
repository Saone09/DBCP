package com.banking.repository;

import com.banking.model.KYCApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface KYCApplicationRepository extends JpaRepository<KYCApplication, Long> {

    @Query("SELECT k FROM KYCApplication k WHERE k.customer.id = :customerId")
    java.util.List<KYCApplication> findByCustomerId(@Param("customerId") Long customerId);

    @Query("SELECT k FROM KYCApplication k WHERE k.status = :status")
    java.util.List<KYCApplication> findByStatus(@Param("status") KYCStatus status);
}