package com.bit.backend.repositories;

import com.bit.backend.entities.FeeInvoiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeeInvoiceRepository extends JpaRepository<FeeInvoiceEntity, Long> {

    List<FeeInvoiceEntity> findByEnrollment_Id(Long enrollmentId);
}