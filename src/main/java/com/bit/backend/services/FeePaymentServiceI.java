package com.bit.backend.services;

import com.bit.backend.dtos.FeePaymentDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface FeePaymentServiceI {

    FeePaymentDto addFeePayment(FeePaymentDto feePaymentDto);

    List<FeePaymentDto> getAllFeePayments();

    Page<FeePaymentDto> getFeePaymentsPage(int page, int size);

    FeePaymentDto getFeePaymentById(long id);

    FeePaymentDto updateFeePayment(long id, FeePaymentDto feePaymentDto);

    FeePaymentDto deleteFeePayment(long id);
}