package com.bit.backend.services.impl;


import com.bit.backend.dtos.FeeInvoiceDto;
import com.bit.backend.entities.*;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.FeeInvoiceMapper;
import com.bit.backend.repositories.*;
import com.bit.backend.services.FeeInvoiceServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@Service
public class FeeInvoiceServiceImpl implements FeeInvoiceServiceI {

    private final FeeInvoiceRepository feeInvoiceRepository;
    private final ChildRepository childRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ParentRepository parentRepository;
    private final StatusRepository statusRepository;
    private final FeeInvoiceMapper feeInvoiceMapper;

    public FeeInvoiceServiceImpl(FeeInvoiceRepository feeInvoiceRepository,
                                 ChildRepository childRepository,
                                 EnrollmentRepository enrollmentRepository,
                                 ParentRepository parentRepository,
                                 StatusRepository statusRepository,
                                 FeeInvoiceMapper feeInvoiceMapper) {
        this.feeInvoiceRepository = feeInvoiceRepository;
        this.childRepository = childRepository;
        this.enrollmentRepository = enrollmentRepository;
        this.parentRepository = parentRepository;
        this.statusRepository = statusRepository;
        this.feeInvoiceMapper = feeInvoiceMapper;
    }

    private static AppException invalid(String message) {
        return new AppException(message, HttpStatus.BAD_REQUEST);
    }

    private static String requiredText(String value, int min, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() < min || text.length() > max) {
            throw invalid(label + " must contain " + min + " to " + max + " characters.");
        }
        return text;
    }

    private static String optionalText(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.length() > max) {
            throw invalid(label + " cannot exceed " + max + " characters.");
        }
        return text;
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
    public FeeInvoiceDto addFeeInvoice(FeeInvoiceDto feeInvoiceDto) {
        validateInvoiceBasics(feeInvoiceDto);
        FeeInvoiceEntity entity = feeInvoiceMapper.toFeeInvoiceEntity(feeInvoiceDto);
        entity.setId(null);
        entity.setChild(resolveChild(feeInvoiceDto));
        entity.setEnrollment(resolveEnrollment(feeInvoiceDto));
        entity.setParent(resolveParent(feeInvoiceDto));
        entity.setStatus(resolveStatus(feeInvoiceDto));
        validateInvoiceRelations(entity.getChild(), entity.getEnrollment(), entity.getParent(), null);
        ensureNoDuplicateInvoice(entity.getChild(), feeInvoiceDto.getBillingMonth(), null);

        FeeInvoiceEntity saved = feeInvoiceRepository.save(entity);

        if (saved.getInvoiceCode() == null || saved.getInvoiceCode().isBlank()) {
            saved.setInvoiceCode("INV-" + saved.getId());
            saved = feeInvoiceRepository.save(saved);
        }

        return feeInvoiceMapper.toFeeInvoiceDto(saved);
    }

    @Override
    public List<FeeInvoiceDto> getAllFeeInvoices() {
        return feeInvoiceMapper.toFeeInvoiceDtoList(feeInvoiceRepository.findAll());
    }

    @Override
    public Page<FeeInvoiceDto> getFeeInvoicesPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return feeInvoiceRepository.findAll(pageable).map(feeInvoiceMapper::toFeeInvoiceDto);
    }

    @Override
    public FeeInvoiceDto getFeeInvoiceById(long id) {
        FeeInvoiceEntity entity = feeInvoiceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee invoice not found", HttpStatus.NOT_FOUND
                ));

        return feeInvoiceMapper.toFeeInvoiceDto(entity);
    }

    @Override
    @Transactional
    public FeeInvoiceDto updateFeeInvoice(long id, FeeInvoiceDto feeInvoiceDto) {
        validateInvoiceBasics(feeInvoiceDto);
        FeeInvoiceEntity existing = feeInvoiceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee invoice not found", HttpStatus.NOT_FOUND
                ));

        existing.setBillingMonth(feeInvoiceDto.getBillingMonth());
        existing.setAmount(feeInvoiceDto.getAmount());
        existing.setDueDate(feeInvoiceDto.getDueDate());
        existing.setChild(resolveChild(feeInvoiceDto));
        existing.setEnrollment(resolveEnrollment(feeInvoiceDto));
        existing.setParent(resolveParent(feeInvoiceDto));
        existing.setStatus(resolveStatus(feeInvoiceDto));
        validateInvoiceRelations(existing.getChild(), existing.getEnrollment(), existing.getParent(), id);
        ensureNoDuplicateInvoice(existing.getChild(), feeInvoiceDto.getBillingMonth(), id);

        if (feeInvoiceDto.getInvoiceCode() != null
                && !feeInvoiceDto.getInvoiceCode().isBlank()) {
            existing.setInvoiceCode(feeInvoiceDto.getInvoiceCode());
        }

        return feeInvoiceMapper.toFeeInvoiceDto(
                feeInvoiceRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public FeeInvoiceDto deleteFeeInvoice(long id) {
        FeeInvoiceEntity existing = feeInvoiceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Fee invoice not found", HttpStatus.NOT_FOUND
                ));

        FeeInvoiceDto dto = feeInvoiceMapper.toFeeInvoiceDto(existing);
        feeInvoiceRepository.delete(existing);

        return dto;
    }

    private void validateInvoiceBasics(FeeInvoiceDto dto) {
        String month = requiredText(dto.getBillingMonth(), 3, 20, "Billing month");
        parseBillingMonth(month);
        dto.setBillingMonth(month);
        positiveMoney(dto.getAmount(), "Invoice amount");
        if (dto.getDueDate() == null) throw new AppException("Invoice due date is required.", HttpStatus.BAD_REQUEST);
        if (dto.getInvoiceCode() != null) dto.setInvoiceCode(optionalText(dto.getInvoiceCode(), 50, "Invoice code"));
    }

    private YearMonth parseBillingMonth(String value) {
        try {
            if (value.matches("\\d{4}-\\d{2}")) return YearMonth.parse(value);
            return YearMonth.parse(value, DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH));
        } catch (DateTimeParseException ex) {
            throw new AppException("Billing month must use a valid month and year.", HttpStatus.BAD_REQUEST);
        }
    }

    private void validateInvoiceRelations(ChildEntity child, EnrollmentEntity enrollment,
                                          ParentEntity parent, Long updatingId) {
        if (enrollment.getChild() == null || !enrollment.getChild().getId().equals(child.getId())) {
            throw new AppException("The selected enrollment does not belong to the selected child.", HttpStatus.BAD_REQUEST);
        }
        if (enrollment.getParent() == null || !enrollment.getParent().getId().equals(parent.getId())
                || child.getParent() == null || !child.getParent().getId().equals(parent.getId())) {
            throw new AppException("The selected parent / guardian must be linked to the selected child and enrollment.", HttpStatus.BAD_REQUEST);
        }
    }

    private void ensureNoDuplicateInvoice(ChildEntity child, String billingMonth, Long updatingId) {
        YearMonth requested = parseBillingMonth(billingMonth);
        boolean exists = feeInvoiceRepository.findAll().stream().anyMatch(item -> {
            if (updatingId != null && updatingId.equals(item.getId())) return false;
            if (item.getChild() == null || !item.getChild().getId().equals(child.getId())) return false;
            try {
                return parseBillingMonth(item.getBillingMonth()).equals(requested);
            } catch (AppException ignored) {
                return false;
            }
        });
        if (exists)
            throw new AppException("An invoice already exists for this child and billing month.", HttpStatus.CONFLICT);
    }

    private ChildEntity resolveChild(FeeInvoiceDto dto) {
        if (dto.getChild() == null || dto.getChild().getId() == null) {
            throw new AppException("Child is required", HttpStatus.BAD_REQUEST);
        }

        return childRepository.findById(dto.getChild().getId())
                .orElseThrow(() -> new AppException(
                        "Child not found", HttpStatus.BAD_REQUEST
                ));
    }

    private EnrollmentEntity resolveEnrollment(FeeInvoiceDto dto) {
        if (dto.getEnrollment() == null || dto.getEnrollment().getId() == null) {
            throw new AppException("Enrollment is required", HttpStatus.BAD_REQUEST);
        }

        return enrollmentRepository.findById(dto.getEnrollment().getId())
                .orElseThrow(() -> new AppException(
                        "Enrollment not found", HttpStatus.BAD_REQUEST
                ));
    }

    private ParentEntity resolveParent(FeeInvoiceDto dto) {
        if (dto.getParent() == null || dto.getParent().getId() == null) {
            throw new AppException("Parent is required", HttpStatus.BAD_REQUEST);
        }

        return parentRepository.findById(dto.getParent().getId())
                .orElseThrow(() -> new AppException(
                        "Parent not found", HttpStatus.BAD_REQUEST
                ));
    }

    private StatusEntity resolveStatus(FeeInvoiceDto dto) {
        if (dto.getStatus() == null || dto.getStatus().getId() == null) {
            throw new AppException("Status is required", HttpStatus.BAD_REQUEST);
        }

        return statusRepository.findById(dto.getStatus().getId())
                .orElseThrow(() -> new AppException(
                        "Status not found", HttpStatus.BAD_REQUEST
                ));
    }

}