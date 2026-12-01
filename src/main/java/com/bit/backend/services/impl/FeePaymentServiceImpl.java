package com.bit.backend.services.impl;


import com.bit.backend.dtos.FeePaymentDto;
import com.bit.backend.entities.FeeInvoiceEntity;
import com.bit.backend.entities.FeePaymentEntity;
import com.bit.backend.entities.StaffEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.FeePaymentMapper;
import com.bit.backend.repositories.FeeInvoiceRepository;
import com.bit.backend.repositories.FeePaymentRepository;
import com.bit.backend.repositories.StaffRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.services.EnrollmentServiceI;
import com.bit.backend.services.FeePaymentServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class FeePaymentServiceImpl implements FeePaymentServiceI {

    private final FeePaymentRepository feePaymentRepository;
    private final FeeInvoiceRepository feeInvoiceRepository;
    private final StaffRepository staffRepository;
    private final StatusRepository statusRepository;
    private final FeePaymentMapper feePaymentMapper;
    private final EnrollmentServiceI enrollmentServiceI;

    public FeePaymentServiceImpl(FeePaymentRepository feePaymentRepository,
                                 FeeInvoiceRepository feeInvoiceRepository,
                                 StaffRepository staffRepository,
                                 StatusRepository statusRepository,
                                 FeePaymentMapper feePaymentMapper,
                                 EnrollmentServiceI enrollmentServiceI) {
        this.feePaymentRepository = feePaymentRepository;
        this.feeInvoiceRepository = feeInvoiceRepository;
        this.staffRepository = staffRepository;
        this.statusRepository = statusRepository;
        this.feePaymentMapper = feePaymentMapper;
        this.enrollmentServiceI = enrollmentServiceI;
    }

    private static AppException invalid(String message) {
        return new AppException(message, HttpStatus.BAD_REQUEST);
    }

    private static String optionalText(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw invalid(label + " cannot exceed " + max + " characters.");
        }
        return text;
    }

    private static void notFuture(LocalDate value, String label) {
        if (value != null && value.isAfter(LocalDate.now())) {
            throw invalid(label + " cannot be in the future.");
        }
    }

    private static void notFuture(LocalDateTime value, String label) {
        if (value != null && value.isAfter(LocalDateTime.now())) {
            throw invalid(label + " cannot be in the future.");
        }
    }

    private static void optionalMoney(BigDecimal value, String label) {
        if (value == null) return;
        BigDecimal normalized = value.stripTrailingZeros();
        if (value.signum() < 0 || normalized.scale() > 2 || normalized.precision() - normalized.scale() > 8) {
            throw invalid(label + " must be non-negative and fit the supported amount format (maximum 2 decimal places).");
        }
    }

    private static void positiveMoney(BigDecimal value, String label) {
        optionalMoney(value, label);
        if (value == null || value.signum() <= 0) {
            throw invalid(label + " must be greater than zero.");
        }
    }

    @Override
    @Transactional
    public FeePaymentDto addFeePayment(FeePaymentDto feePaymentDto) {
        validatePayment(feePaymentDto, null);
        FeePaymentEntity entity = feePaymentMapper.toFeePaymentEntity(feePaymentDto);
        entity.setId(null);
        entity.setInvoice(resolveInvoice(feePaymentDto));
        entity.setReceivedBy(resolveStaff(feePaymentDto));
        entity.setStatus(resolveStatus(feePaymentDto));

        FeePaymentEntity saved = feePaymentRepository.saveAndFlush(entity);

        // The enrollment becomes Active inside the same transaction when this
        // payment completes the invoice linked to that enrollment.
        enrollmentServiceI.activateEnrollmentForPaidInvoice(saved.getInvoice().getId());

        return feePaymentMapper.toFeePaymentDto(saved);
    }

    @Override
    public List<FeePaymentDto> getAllFeePayments() {
        return feePaymentMapper.toFeePaymentDtoList(feePaymentRepository.findAll());
    }

    @Override
    public Page<FeePaymentDto> getFeePaymentsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return feePaymentRepository.findAll(pageable).map(feePaymentMapper::toFeePaymentDto);
    }

    @Override
    public FeePaymentDto getFeePaymentById(long id) {
        FeePaymentEntity entity = feePaymentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee payment not found", HttpStatus.NOT_FOUND
                ));

        return feePaymentMapper.toFeePaymentDto(entity);
    }

    @Override
    @Transactional
    public FeePaymentDto updateFeePayment(long id, FeePaymentDto feePaymentDto) {
        validatePayment(feePaymentDto, id);
        FeePaymentEntity existing = feePaymentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee payment not found", HttpStatus.NOT_FOUND
                ));

        existing.setPaymentDate(feePaymentDto.getPaymentDate());
        existing.setAmount(feePaymentDto.getAmount());
        existing.setPaymentMethod(feePaymentDto.getPaymentMethod());
        existing.setReferenceNo(feePaymentDto.getReferenceNo());
        existing.setInvoice(resolveInvoice(feePaymentDto));
        existing.setReceivedBy(resolveStaff(feePaymentDto));
        existing.setStatus(resolveStatus(feePaymentDto));

        FeePaymentEntity saved = feePaymentRepository.saveAndFlush(existing);

        // Editing a payment can also complete the linked enrollment invoice.
        enrollmentServiceI.activateEnrollmentForPaidInvoice(saved.getInvoice().getId());

        return feePaymentMapper.toFeePaymentDto(saved);
    }

    @Override
    @Transactional
    public FeePaymentDto deleteFeePayment(long id) {
        FeePaymentEntity existing = feePaymentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee payment not found", HttpStatus.NOT_FOUND
                ));

        FeePaymentDto dto = feePaymentMapper.toFeePaymentDto(existing);
        feePaymentRepository.delete(existing);

        return dto;
    }

    private void validatePayment(FeePaymentDto dto, Long updatingId) {
        if (dto.getPaymentDate() == null) throw new AppException("Payment date is required.", HttpStatus.BAD_REQUEST);
        notFuture(dto.getPaymentDate(), "Payment date");
        positiveMoney(dto.getAmount(), "Payment amount");
        String method = dto.getPaymentMethod() == null ? "" : dto.getPaymentMethod().trim();
        if (!Set.of("Cash", "Bank Transfer", "Card").contains(method)) {
            throw new AppException("Select a valid payment method.", HttpStatus.BAD_REQUEST);
        }
        dto.setPaymentMethod(method);
        String reference = optionalText(dto.getReferenceNo(), 50, "Payment reference");
        if (("Bank Transfer".equals(method) || "Card".equals(method)) && reference.isBlank()) {
            throw new AppException("A transaction or receipt reference is required for Bank Transfer and Card payments.", HttpStatus.BAD_REQUEST);
        }
        dto.setReferenceNo(reference);
        FeeInvoiceEntity invoice = resolveInvoice(dto);
        if (invoice.getAmount() == null || invoice.getAmount().signum() <= 0) {
            throw new AppException("The selected invoice does not have a valid amount.", HttpStatus.BAD_REQUEST);
        }
        BigDecimal alreadyPaid = feePaymentRepository.findByInvoice_Id(invoice.getId()).stream()
                .filter(item -> updatingId == null || !updatingId.equals(item.getId()))
                .map(FeePaymentEntity::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal outstanding = invoice.getAmount().subtract(alreadyPaid);
        if (outstanding.signum() <= 0) {
            throw new AppException("This invoice is already fully paid.", HttpStatus.CONFLICT);
        }
        if (dto.getAmount().compareTo(outstanding) > 0) {
            throw new AppException("Payment amount exceeds the remaining invoice balance.", HttpStatus.BAD_REQUEST);
        }
    }

    private FeeInvoiceEntity resolveInvoice(FeePaymentDto dto) {
        if (dto.getInvoice() == null || dto.getInvoice().getId() == null) {
            throw new AppException("Invoice is required", HttpStatus.BAD_REQUEST);
        }

        return feeInvoiceRepository.findById(dto.getInvoice().getId())
                .orElseThrow(() -> new AppException(
                        "Fee invoice not found", HttpStatus.BAD_REQUEST
                ));
    }

    private StaffEntity resolveStaff(FeePaymentDto dto) {
        if (dto.getReceivedBy() == null || dto.getReceivedBy().getId() == null) {
            throw new AppException("Receiving staff is required", HttpStatus.BAD_REQUEST);
        }

        return staffRepository.findById(dto.getReceivedBy().getId())
                .orElseThrow(() -> new AppException(
                        "Staff not found", HttpStatus.BAD_REQUEST
                ));
    }

    private StatusEntity resolveStatus(FeePaymentDto dto) {
        return statusRepository.findByName("Paid")
                .orElseThrow(() -> new AppException(
                        "Paid status is missing. Add it in Status Management before recording payments.",
                        HttpStatus.BAD_REQUEST
                ));
    }

}