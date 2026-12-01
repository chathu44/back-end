package com.bit.backend.services;

import com.bit.backend.dtos.FeeInvoiceDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface FeeInvoiceServiceI {

    FeeInvoiceDto addFeeInvoice(FeeInvoiceDto feeInvoiceDto);

    List<FeeInvoiceDto> getAllFeeInvoices();

    Page<FeeInvoiceDto> getFeeInvoicesPage(int page, int size);

    FeeInvoiceDto getFeeInvoiceById(long id);

    FeeInvoiceDto updateFeeInvoice(long id, FeeInvoiceDto feeInvoiceDto);

    FeeInvoiceDto deleteFeeInvoice(long id);
}