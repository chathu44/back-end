package com.bit.backend.repositories;

import com.bit.backend.entities.FeePaymentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FeePaymentRepository extends JpaRepository<FeePaymentEntity, Long> {

    List<FeePaymentEntity> findByInvoice_Id(Long invoiceId);
}