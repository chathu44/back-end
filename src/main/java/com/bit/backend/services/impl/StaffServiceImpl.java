package com.bit.backend.services.impl;


import com.bit.backend.dtos.StaffDto;
import com.bit.backend.entities.ClassroomEntity;
import com.bit.backend.entities.StaffEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.entities.UserEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.StaffMapper;
import com.bit.backend.repositories.ClassroomRepository;
import com.bit.backend.repositories.StaffRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.repositories.UserRepository;
import com.bit.backend.services.StaffServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class StaffServiceImpl implements StaffServiceI {

    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("^[\\p{L}\\p{M}][\\p{L}\\p{M}\\s.'’\\-]*$");
    private static final Pattern SRI_LANKAN_PHONE_PATTERN = Pattern.compile("^(?:0[1-9]\\d{8}|\\+94[1-9]\\d{8}|94[1-9]\\d{8})$");
    private static final Pattern NIC_PATTERN = Pattern.compile("^(?:\\d{9}[vVxX]|\\d{12})$");
    private final StaffRepository staffRepository;
    private final UserRepository userRepository;
    private final ClassroomRepository classroomRepository;
    private final StatusRepository statusRepository;
    private final StaffMapper staffMapper;

    public StaffServiceImpl(
            StaffRepository staffRepository,
            UserRepository userRepository,
            ClassroomRepository classroomRepository,
            StatusRepository statusRepository,
            StaffMapper staffMapper) {
        this.staffRepository = staffRepository;
        this.userRepository = userRepository;
        this.classroomRepository = classroomRepository;
        this.statusRepository = statusRepository;
        this.staffMapper = staffMapper;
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

    private static String personName(String value, int max, String label) {
        String text = requiredText(value, 2, max, label);
        if (!PERSON_NAME_PATTERN.matcher(text).matches()) {
            throw invalid(label + " may contain letters, spaces, initials, apostrophes and hyphens only.");
        }
        return text;
    }

    private static String sriLankanPhone(String value, String label) {
        String text = value == null ? "" : value.trim();
        String compact = text.replaceAll("[\\s().-]", "");
        if (!SRI_LANKAN_PHONE_PATTERN.matcher(compact).matches()) {
            throw invalid("Enter a valid Sri Lankan " + label + " number.");
        }
        if (compact.startsWith("0")) return "+94" + compact.substring(1);
        if (compact.startsWith("94")) return "+" + compact;
        return compact;
    }

    private static String optionalNic(String value, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) return null;
        if (!NIC_PATTERN.matcher(text).matches()) {
            throw invalid(label + " must be 9 digits followed by V/X or 12 digits.");
        }
        return text;
    }

    private static LocalDate requiredDate(LocalDate value, String label) {
        if (value == null) throw invalid(label + " is required.");
        return value;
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

    @Override
    @Transactional
    public StaffDto addStaff(StaffDto staffDto) {
        validateStaff(staffDto, null);
        UserEntity user = resolveUser(staffDto);
        ClassroomEntity classroom = resolveClassroom(staffDto);
        StatusEntity status = resolveStatus(staffDto);

        staffDto.setFullName(staffDto.getFullName().trim());
        staffDto.setStaffCode(staffDto.getStaffCode() == null ? null : staffDto.getStaffCode().trim());
        staffDto.setPhone(sriLankanPhone(staffDto.getPhone(), "staff phone"));
        staffDto.setNic(optionalNic(staffDto.getNic(), "NIC"));
        StaffEntity entity = staffMapper.toStaffEntity(staffDto);

        entity.setId(null);
        entity.setUser(user);
        entity.setClassroom(classroom);
        entity.setStatus(status);

        StaffEntity saved = staffRepository.save(entity);

        if (saved.getStaffCode() == null
                || saved.getStaffCode().isBlank()) {
            saved.setStaffCode("STF-" + saved.getId());
            saved = staffRepository.save(saved);
        }

        return staffMapper.toStaffDto(saved);
    }

    @Override
    public List<StaffDto> getAllStaff() {
        return staffMapper.toStaffDtoList(staffRepository.findAll());
    }

    @Override
    public Page<StaffDto> getStaffPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return staffRepository.findAll(pageable).map(staffMapper::toStaffDto);
    }

    @Override
    public StaffDto getStaffById(long id) {
        StaffEntity entity = staffRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Staff not found",
                        HttpStatus.NOT_FOUND
                ));

        return staffMapper.toStaffDto(entity);
    }

    @Override
    @Transactional
    public StaffDto updateStaff(long id, StaffDto staffDto) {
        validateStaff(staffDto, id);
        StaffEntity existing = staffRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Staff not found",
                        HttpStatus.NOT_FOUND
                ));

        UserEntity user = resolveUser(staffDto);
        ClassroomEntity classroom = resolveClassroom(staffDto);
        StatusEntity status = resolveStatus(staffDto);

        existing.setFullName(staffDto.getFullName().trim());
        existing.setRole(staffDto.getRole().trim());
        existing.setPhone(sriLankanPhone(staffDto.getPhone(), "staff phone"));
        existing.setNic(optionalNic(staffDto.getNic(), "NIC"));
        existing.setHireDate(staffDto.getHireDate());
        existing.setUser(user);
        existing.setClassroom(classroom);
        existing.setStatus(status);

        if (staffDto.getStaffCode() != null
                && !staffDto.getStaffCode().isBlank()) {
            existing.setStaffCode(staffDto.getStaffCode());
        }

        return staffMapper.toStaffDto(
                staffRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public StaffDto deleteStaff(long id) {
        StaffEntity existing = staffRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Staff not found",
                        HttpStatus.NOT_FOUND
                ));

        StaffDto dto = staffMapper.toStaffDto(existing);

        staffRepository.delete(existing);

        return dto;
    }

    private void validateStaff(StaffDto dto, Long updatingId) {
        dto.setFullName(personName(dto.getFullName(), 150, "Staff name"));
        String role = dto.getRole() == null ? "" : dto.getRole().trim();
        if (!List.of("Caregiver", "Assistant Teacher", "Teacher", "Receptionist").contains(role)) {
            throw new AppException("Select a valid staff role.", HttpStatus.BAD_REQUEST);
        }
        dto.setRole(role);
        dto.setStaffCode(optionalText(dto.getStaffCode(), 50, "Staff code"));
        requiredDate(dto.getHireDate(), "Hire date");
        notFuture(dto.getHireDate(), "Hire date");
        optionalNic(dto.getNic(), "NIC");
        sriLankanPhone(dto.getPhone(), "staff phone");
        if (dto.getStaffCode() != null && !dto.getStaffCode().isBlank()) {
            boolean duplicate = updatingId == null
                    ? staffRepository.existsByStaffCodeIgnoreCase(dto.getStaffCode())
                    : staffRepository.existsByStaffCodeIgnoreCaseAndIdNot(dto.getStaffCode(), updatingId);
            if (duplicate) throw new AppException("Staff code already exists.", HttpStatus.CONFLICT);
        }
    }

    private UserEntity resolveUser(StaffDto dto) {
        if (dto.getUser() == null) {
            return null;
        }

        if (dto.getUser().getId() == null) {
            throw new AppException(
                    "User ID is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return userRepository.findById(dto.getUser().getId())
                .orElseThrow(() -> new AppException(
                        "User not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

    private ClassroomEntity resolveClassroom(StaffDto dto) {
        if (dto.getClassroom() == null) {
            return null;
        }

        if (dto.getClassroom().getId() == null) {
            throw new AppException(
                    "Classroom ID is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return classroomRepository.findById(dto.getClassroom().getId())
                .orElseThrow(() -> new AppException(
                        "Classroom not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

    private StatusEntity resolveStatus(StaffDto dto) {
        if (dto.getStatus() == null || dto.getStatus().getId() == null) {
            throw new AppException(
                    "Status is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return statusRepository.findById(dto.getStatus().getId())
                .orElseThrow(() -> new AppException(
                        "Status not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

}