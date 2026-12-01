package com.bit.backend.services.impl;

import com.bit.backend.dtos.EnrollmentDto;
import com.bit.backend.entities.*;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.EnrollmentMapper;
import com.bit.backend.repositories.*;
import com.bit.backend.services.EnrollmentServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;


@Service
public class EnrollmentServiceImpl implements EnrollmentServiceI {

    private final EnrollmentRepository enrollmentRepository;
    private final ChildRepository childRepository;
    private final ParentRepository parentRepository;
    private final ProgramRepository programRepository;
    private final ClassroomRepository classroomRepository;
    private final StatusRepository statusRepository;
    private final FeeInvoiceRepository feeInvoiceRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final EnrollmentMapper enrollmentMapper;

    public EnrollmentServiceImpl(
            EnrollmentRepository enrollmentRepository,
            ChildRepository childRepository,
            ParentRepository parentRepository,
            ProgramRepository programRepository,
            ClassroomRepository classroomRepository,
            StatusRepository statusRepository,
            FeeInvoiceRepository feeInvoiceRepository,
            FeePaymentRepository feePaymentRepository,
            EnrollmentMapper enrollmentMapper) {
        this.enrollmentRepository = enrollmentRepository;
        this.childRepository = childRepository;
        this.parentRepository = parentRepository;
        this.programRepository = programRepository;
        this.classroomRepository = classroomRepository;
        this.statusRepository = statusRepository;
        this.feeInvoiceRepository = feeInvoiceRepository;
        this.feePaymentRepository = feePaymentRepository;
        this.enrollmentMapper = enrollmentMapper;
    }

    @Override
    @Transactional
    public EnrollmentDto addEnrollment(EnrollmentDto enrollmentDto) {
        validateEnrollmentDates(enrollmentDto);
        ChildEntity child = resolveChild(enrollmentDto);
        ParentEntity parent = resolveParent(enrollmentDto);
        ProgramEntity program = resolveProgram(enrollmentDto);
        ClassroomEntity classroom = resolveClassroom(enrollmentDto);
        ensureParentMatchesChild(child, parent);
        ensureEnrollmentPartiesAndProgramAreActive(child, parent, program);
        ensureNoOverlappingEnrollment(child, program, enrollmentDto.getStartDate(), enrollmentDto.getEndDate(), null);
        StatusEntity status = statusRepository.findByName("Pending")
                .orElseThrow(() -> new AppException("Pending status is missing. Add it in Status Management before registering enrollments.", HttpStatus.BAD_REQUEST));

        EnrollmentEntity entity =
                enrollmentMapper.toEnrollmentEntity(enrollmentDto);

        entity.setId(null);
        entity.setChild(child);
        entity.setParent(parent);
        entity.setProgram(program);
        entity.setClassroom(classroom);
        entity.setStatus(status);

        EnrollmentEntity saved = enrollmentRepository.save(entity);

        if (saved.getEnrollmentCode() == null
                || saved.getEnrollmentCode().isBlank()) {
            saved.setEnrollmentCode("ENR-" + saved.getId());
            saved = enrollmentRepository.save(saved);
        }

        return enrollmentMapper.toEnrollmentDto(saved);
    }

    @Override
    public List<EnrollmentDto> getAllEnrollments() {
        return enrollmentMapper.toEnrollmentDtoList(
                enrollmentRepository.findAll()
        );
    }

    @Override
    public Page<EnrollmentDto> getEnrollmentsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return enrollmentRepository.findAll(pageable).map(enrollmentMapper::toEnrollmentDto);
    }

    @Override
    public EnrollmentDto getEnrollmentById(long id) {
        EnrollmentEntity entity = enrollmentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Enrollment not found",
                        HttpStatus.NOT_FOUND
                ));

        return enrollmentMapper.toEnrollmentDto(entity);
    }

    @Override
    @Transactional
    public EnrollmentDto updateEnrollment(
            long id, EnrollmentDto enrollmentDto) {
        validateEnrollmentDates(enrollmentDto);
        EnrollmentEntity existing = enrollmentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Enrollment not found",
                        HttpStatus.NOT_FOUND
                ));

        ChildEntity child = resolveChild(enrollmentDto);
        ParentEntity parent = resolveParent(enrollmentDto);
        ProgramEntity program = resolveProgram(enrollmentDto);
        ClassroomEntity classroom = resolveClassroom(enrollmentDto);
        StatusEntity status = resolveStatus(enrollmentDto);
        ensureParentMatchesChild(child, parent);

        boolean pendingToActive =
                existing.getStatus() != null
                        && "pending".equals(normalizeStatus(existing.getStatus().getName()))
                        && "active".equals(normalizeStatus(status.getName()));

        if (pendingToActive && !hasFullyPaidInvoiceForEnrollment(existing.getId())) {
            throw new AppException(
                    "This enrollment must remain Pending until its linked fee invoice is fully paid. Record the payment in Fee & Payment Management.",
                    HttpStatus.CONFLICT
            );
        }
        if (isCapacityOccupying(status) || "pending".equals(normalizeStatus(status.getName()))) {
            ensureEnrollmentPartiesAndProgramAreActive(child, parent, program);
        }
        ensureNoOverlappingEnrollment(child, program, enrollmentDto.getStartDate(), enrollmentDto.getEndDate(), id);
        if (isCapacityOccupying(status)) {
            ensureClassroomCapacity(classroom, enrollmentDto.getStartDate(), enrollmentDto.getEndDate(), id);
        }

        existing.setEnrollDate(enrollmentDto.getEnrollDate());
        existing.setStartDate(enrollmentDto.getStartDate());
        existing.setEndDate(enrollmentDto.getEndDate());
        existing.setChild(child);
        existing.setParent(parent);
        existing.setProgram(program);
        existing.setClassroom(classroom);
        existing.setStatus(status);

        if (enrollmentDto.getEnrollmentCode() != null
                && !enrollmentDto.getEnrollmentCode().isBlank()) {
            existing.setEnrollmentCode(enrollmentDto.getEnrollmentCode());
        }

        return enrollmentMapper.toEnrollmentDto(
                enrollmentRepository.save(existing)
        );
    }

    /**
     * Activates a pending enrollment only after the invoice linked to it has
     * been fully paid. This method participates in the fee-payment transaction,
     * so the payment and enrollment activation either both succeed or both roll back.
     */
    @Override
    @Transactional
    public void activateEnrollmentForPaidInvoice(long invoiceId) {
        FeeInvoiceEntity invoice = feeInvoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new AppException(
                        "Fee invoice not found while checking enrollment payment.",
                        HttpStatus.NOT_FOUND
                ));

        EnrollmentEntity enrollment = invoice.getEnrollment();
        if (enrollment == null || enrollment.getId() == null) {
            throw new AppException(
                    "The fee invoice is not linked to an enrollment.",
                    HttpStatus.BAD_REQUEST
            );
        }

        BigDecimal invoiceAmount = invoice.getAmount();
        if (invoiceAmount == null || invoiceAmount.signum() <= 0) {
            throw new AppException(
                    "The linked fee invoice does not have a valid amount.",
                    HttpStatus.BAD_REQUEST
            );
        }

        BigDecimal totalPaid = totalPaidForInvoice(invoiceId);
        if (totalPaid.compareTo(invoiceAmount) < 0) {
            return;
        }

        EnrollmentEntity existing = enrollmentRepository.findById(enrollment.getId())
                .orElseThrow(() -> new AppException(
                        "Enrollment linked to this invoice was not found.",
                        HttpStatus.NOT_FOUND
                ));

        // Do not reactivate completed, withdrawn, or already-active enrollments.
        if (existing.getStatus() == null
                || !"pending".equals(normalizeStatus(existing.getStatus().getName()))) {
            return;
        }

        ensureParentMatchesChild(existing.getChild(), existing.getParent());
        ensureEnrollmentPartiesAndProgramAreActive(
                existing.getChild(),
                existing.getParent(),
                existing.getProgram()
        );
        ensureNoOverlappingEnrollment(
                existing.getChild(),
                existing.getProgram(),
                existing.getStartDate(),
                existing.getEndDate(),
                existing.getId()
        );
        ensureClassroomCapacity(
                existing.getClassroom(),
                existing.getStartDate(),
                existing.getEndDate(),
                existing.getId()
        );

        StatusEntity activeStatus = statusRepository.findByName("Active")
                .orElseThrow(() -> new AppException(
                        "Active status is missing. Add it in Status Management before activating paid enrollments.",
                        HttpStatus.BAD_REQUEST
                ));

        existing.setStatus(activeStatus);
        enrollmentRepository.save(existing);
    }

    private boolean hasFullyPaidInvoiceForEnrollment(Long enrollmentId) {
        if (enrollmentId == null) {
            return false;
        }

        return feeInvoiceRepository.findByEnrollment_Id(enrollmentId).stream()
                .anyMatch(invoice -> {
                    if (invoice.getId() == null
                            || invoice.getAmount() == null
                            || invoice.getAmount().signum() <= 0) {
                        return false;
                    }

                    return totalPaidForInvoice(invoice.getId())
                            .compareTo(invoice.getAmount()) >= 0;
                });
    }

    private BigDecimal totalPaidForInvoice(Long invoiceId) {
        return feePaymentRepository.findByInvoice_Id(invoiceId).stream()
                .map(FeePaymentEntity::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    @Transactional
    public EnrollmentDto deleteEnrollment(long id) {
        EnrollmentEntity existing = enrollmentRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Enrollment not found",
                        HttpStatus.NOT_FOUND
                ));

        EnrollmentDto dto = enrollmentMapper.toEnrollmentDto(existing);
        enrollmentRepository.delete(existing);

        return dto;
    }


    private void validateEnrollmentDates(EnrollmentDto dto) {
        if (dto.getEnrollDate() == null || dto.getStartDate() == null) {
            throw new AppException("Enrollment date and start date are required.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getEnrollDate().isAfter(LocalDate.now())) {
            throw new AppException("Enrollment date cannot be in the future.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getStartDate().isBefore(dto.getEnrollDate())) {
            throw new AppException("Enrollment start date cannot be earlier than the enrollment date.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getEndDate() != null && dto.getEndDate().isBefore(dto.getStartDate())) {
            throw new AppException("Enrollment end date cannot be earlier than the start date.", HttpStatus.BAD_REQUEST);
        }
    }


    private void ensureEnrollmentPartiesAndProgramAreActive(ChildEntity child, ParentEntity parent,
                                                            ProgramEntity program) {
        if (child.getStatus() == null || !"active".equals(normalizeStatus(child.getStatus().getName()))) {
            throw new AppException("Only active children can be enrolled.", HttpStatus.BAD_REQUEST);
        }
        if (parent.getStatus() == null || !"active".equals(normalizeStatus(parent.getStatus().getName()))) {
            throw new AppException("Only active parents / guardians can be linked to a new enrollment.", HttpStatus.BAD_REQUEST);
        }
        if (program.getStatus() == null || !"active".equals(normalizeStatus(program.getStatus().getName()))) {
            throw new AppException("Only active daycare programs can be used for enrollment.", HttpStatus.BAD_REQUEST);
        }
    }

    private void ensureParentMatchesChild(ChildEntity child, ParentEntity parent) {
        if (child.getParent() == null || child.getParent().getId() == null
                || !child.getParent().getId().equals(parent.getId())) {
            throw new AppException("Selected parent / guardian is not linked to the selected child.", HttpStatus.BAD_REQUEST);
        }
    }

    private void ensureNoOverlappingEnrollment(ChildEntity child, ProgramEntity program,
                                               LocalDate start, LocalDate end, Long updatingId) {
        LocalDate requestedEnd = end == null ? LocalDate.MAX : end;
        boolean duplicate = enrollmentRepository.findAll().stream().anyMatch(existing -> {
            if (updatingId != null && updatingId.equals(existing.getId())) return false;
            if (existing.getChild() == null || existing.getProgram() == null
                    || !child.getId().equals(existing.getChild().getId())
                    || !program.getId().equals(existing.getProgram().getId())) return false;
            String statusName = existing.getStatus() == null ? "" : existing.getStatus().getName();
            if (Set.of("completed", "withdrawn", "cancelled", "canceled").contains(normalizeStatus(statusName)))
                return false;
            LocalDate existingStart = existing.getStartDate();
            if (existingStart == null) return false;
            LocalDate existingEnd = existing.getEndDate() == null ? LocalDate.MAX : existing.getEndDate();
            return !existingStart.isAfter(requestedEnd) && !existingEnd.isBefore(start);
        });
        if (duplicate) {
            throw new AppException("This child already has an overlapping enrollment in the selected program.", HttpStatus.CONFLICT);
        }
    }

    private void ensureClassroomCapacity(ClassroomEntity classroom, LocalDate start,
                                         LocalDate end, Long updatingId) {
        if (classroom.getCapacity() == null || classroom.getCapacity() < 1) {
            throw new AppException("The selected classroom does not have a valid capacity.", HttpStatus.BAD_REQUEST);
        }
        LocalDate requestedEnd = end == null ? LocalDate.MAX : end;
        long occupied = enrollmentRepository.findAll().stream().filter(existing -> {
            if (updatingId != null && updatingId.equals(existing.getId())) return false;
            if (existing.getClassroom() == null || !classroom.getId().equals(existing.getClassroom().getId()))
                return false;
            if (!isCapacityOccupying(existing.getStatus())) return false;
            LocalDate existingStart = existing.getStartDate();
            if (existingStart == null) return false;
            LocalDate existingEnd = existing.getEndDate() == null ? LocalDate.MAX : existing.getEndDate();
            return !existingStart.isAfter(requestedEnd) && !existingEnd.isBefore(start);
        }).count();
        if (occupied >= classroom.getCapacity()) {
            throw new AppException("The selected classroom has reached its capacity for the requested enrollment dates.", HttpStatus.CONFLICT);
        }
    }

    private boolean isCapacityOccupying(StatusEntity status) {
        if (status == null || status.getName() == null) return false;
        return Set.of("active", "approved", "enrolled", "current").contains(normalizeStatus(status.getName()));
    }

    private String normalizeStatus(String value) {
        return value == null ? "" : value.trim().toLowerCase().replaceAll("[\\s_-]+", "");
    }

    private ChildEntity resolveChild(EnrollmentDto dto) {
        if (dto.getChild() == null || dto.getChild().getId() == null) {
            throw new AppException(
                    "Child is required", HttpStatus.BAD_REQUEST
            );
        }

        return childRepository.findById(dto.getChild().getId())
                .orElseThrow(() -> new AppException(
                        "Child not found", HttpStatus.BAD_REQUEST
                ));
    }

    private ParentEntity resolveParent(EnrollmentDto dto) {
        if (dto.getParent() == null || dto.getParent().getId() == null) {
            throw new AppException(
                    "Parent is required", HttpStatus.BAD_REQUEST
            );
        }

        return parentRepository.findById(dto.getParent().getId())
                .orElseThrow(() -> new AppException(
                        "Parent not found", HttpStatus.BAD_REQUEST
                ));
    }

    private ProgramEntity resolveProgram(EnrollmentDto dto) {
        if (dto.getProgram() == null || dto.getProgram().getId() == null) {
            throw new AppException(
                    "Program is required", HttpStatus.BAD_REQUEST
            );
        }

        return programRepository.findById(dto.getProgram().getId())
                .orElseThrow(() -> new AppException(
                        "Program not found", HttpStatus.BAD_REQUEST
                ));
    }

    private ClassroomEntity resolveClassroom(EnrollmentDto dto) {
        if (dto.getClassroom() == null
                || dto.getClassroom().getId() == null) {
            throw new AppException(
                    "Classroom is required", HttpStatus.BAD_REQUEST
            );
        }

        return classroomRepository.findById(dto.getClassroom().getId())
                .orElseThrow(() -> new AppException(
                        "Classroom not found", HttpStatus.BAD_REQUEST
                ));
    }

    private StatusEntity resolveStatus(EnrollmentDto dto) {
        if (dto.getStatus() == null || dto.getStatus().getId() == null) {
            throw new AppException(
                    "Status is required", HttpStatus.BAD_REQUEST
            );
        }

        return statusRepository.findById(dto.getStatus().getId())
                .orElseThrow(() -> new AppException(
                        "Status not found", HttpStatus.BAD_REQUEST
                ));
    }
}