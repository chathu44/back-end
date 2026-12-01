package com.bit.backend.services.impl;


import com.bit.backend.dtos.AttendanceDto;
import com.bit.backend.entities.*;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.AttendanceMapper;
import com.bit.backend.repositories.*;
import com.bit.backend.services.AttendanceServiceI;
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

@Service
public class AttendanceServiceImpl implements AttendanceServiceI {

    private final AttendanceRepository attendanceRepository;
    private final ChildRepository childRepository;
    private final ClassroomRepository classroomRepository;
    private final StaffRepository staffRepository;
    private final StatusRepository statusRepository;
    private final AttendanceMapper attendanceMapper;

    public AttendanceServiceImpl(
            AttendanceRepository attendanceRepository,
            ChildRepository childRepository,
            ClassroomRepository classroomRepository,
            StaffRepository staffRepository,
            StatusRepository statusRepository,
            AttendanceMapper attendanceMapper) {
        this.attendanceRepository = attendanceRepository;
        this.childRepository = childRepository;
        this.classroomRepository = classroomRepository;
        this.staffRepository = staffRepository;
        this.statusRepository = statusRepository;
        this.attendanceMapper = attendanceMapper;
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
    public AttendanceDto addAttendance(AttendanceDto attendanceDto) {
        validateAttendance(attendanceDto);
        ChildEntity child = resolveChild(attendanceDto);
        ClassroomEntity classroom = resolveClassroom(attendanceDto);
        StatusEntity status = resolveStatus(attendanceDto);
        StaffEntity checkedInBy = resolveCheckedInBy(attendanceDto);
        StaffEntity checkedOutBy = resolveCheckedOutBy(attendanceDto);

        AttendanceEntity entity =
                attendanceMapper.toAttendanceEntity(attendanceDto);

        entity.setId(null);
        entity.setChild(child);
        entity.setClassroom(classroom);
        entity.setStatus(status);
        entity.setCheckedInBy(checkedInBy);
        entity.setCheckedOutBy(checkedOutBy);

        AttendanceEntity saved = attendanceRepository.save(entity);

        return attendanceMapper.toAttendanceDto(saved);
    }

    @Override
    public List<AttendanceDto> getAllAttendances() {
        return attendanceMapper.toAttendanceDtoList(
                attendanceRepository.findAll()
        );
    }

    @Override
    public Page<AttendanceDto> getAttendancesPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return attendanceRepository.findAll(pageable).map(attendanceMapper::toAttendanceDto);
    }

    @Override
    public AttendanceDto getAttendanceById(long id) {
        AttendanceEntity entity = attendanceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Attendance not found",
                        HttpStatus.NOT_FOUND
                ));

        return attendanceMapper.toAttendanceDto(entity);
    }

    @Override
    @Transactional
    public AttendanceDto updateAttendance(
            long id, AttendanceDto attendanceDto) {
        validateAttendance(attendanceDto);
        AttendanceEntity existing = attendanceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Attendance not found",
                        HttpStatus.NOT_FOUND
                ));

        ChildEntity child = resolveChild(attendanceDto);
        ClassroomEntity classroom = resolveClassroom(attendanceDto);
        StatusEntity status = resolveStatus(attendanceDto);
        StaffEntity checkedInBy = resolveCheckedInBy(attendanceDto);
        StaffEntity checkedOutBy = resolveCheckedOutBy(attendanceDto);

        existing.setAttendanceDate(attendanceDto.getAttendanceDate());
        existing.setCheckInTime(attendanceDto.getCheckInTime());
        existing.setCheckOutTime(attendanceDto.getCheckOutTime());
        existing.setPickupPerson(attendanceDto.getPickupPerson());
        existing.setNotes(attendanceDto.getNotes());
        existing.setChild(child);
        existing.setClassroom(classroom);
        existing.setStatus(status);
        existing.setCheckedInBy(checkedInBy);
        existing.setCheckedOutBy(checkedOutBy);

        return attendanceMapper.toAttendanceDto(
                attendanceRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public AttendanceDto deleteAttendance(long id) {
        AttendanceEntity existing = attendanceRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Attendance not found",
                        HttpStatus.NOT_FOUND
                ));

        AttendanceDto dto = attendanceMapper.toAttendanceDto(existing);
        attendanceRepository.delete(existing);

        return dto;
    }

    private void validateAttendance(AttendanceDto dto) {
        notFuture(requiredDate(dto.getAttendanceDate(), "Attendance date"), "Attendance date");
        notFuture(dto.getCheckInTime(), "Check-in time");
        notFuture(dto.getCheckOutTime(), "Check-out time");
        if (dto.getCheckOutTime() != null && dto.getCheckInTime() == null) {
            throw new AppException("A check-out cannot be recorded before check-in.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getCheckInTime() != null && dto.getCheckOutTime() != null
                && dto.getCheckOutTime().isBefore(dto.getCheckInTime())) {
            throw new AppException("Check-out time cannot be earlier than check-in time.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getCheckInTime() != null && !dto.getCheckInTime().toLocalDate().equals(dto.getAttendanceDate())) {
            throw new AppException("Check-in time must belong to the selected attendance date.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getCheckOutTime() != null && !dto.getCheckOutTime().toLocalDate().equals(dto.getAttendanceDate())) {
            throw new AppException("Check-out time must belong to the selected attendance date.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getCheckOutTime() != null && (dto.getPickupPerson() == null || dto.getPickupPerson().trim().isEmpty())) {
            throw new AppException("Pickup person is required when a child is checked out.", HttpStatus.BAD_REQUEST);
        }
        dto.setPickupPerson(optionalText(dto.getPickupPerson(), 100, "Pickup person"));
        dto.setNotes(optionalText(dto.getNotes(), 255, "Attendance notes"));
        if (dto.getChild() == null || dto.getChild().getId() == null
                || dto.getClassroom() == null || dto.getClassroom().getId() == null) {
            throw new AppException("Child and classroom are required for attendance.", HttpStatus.BAD_REQUEST);
        }
        boolean duplicate = attendanceRepository.findAll().stream().anyMatch(item ->
                (dto.getId() == null || !dto.getId().equals(item.getId()))
                        && item.getChild() != null && item.getClassroom() != null
                        && item.getAttendanceDate() != null
                        && item.getChild().getId().equals(dto.getChild().getId())
                        && item.getClassroom().getId().equals(dto.getClassroom().getId())
                        && item.getAttendanceDate().equals(dto.getAttendanceDate()));
        if (duplicate) {
            throw new AppException("An attendance record already exists for this child, classroom and date.", HttpStatus.CONFLICT);
        }
    }

    private ChildEntity resolveChild(AttendanceDto dto) {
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

    private ClassroomEntity resolveClassroom(AttendanceDto dto) {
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

    private StatusEntity resolveStatus(AttendanceDto dto) {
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

    private StaffEntity resolveCheckedInBy(AttendanceDto dto) {
        Long staffId = dto.getCheckedInBy() != null
                ? dto.getCheckedInBy().getId()
                : null;

        if (staffId == null) {
            if (dto.getCheckInTime() != null) {
                throw new AppException(
                        "Check-in staff ID is required when check-in time is recorded",
                        HttpStatus.BAD_REQUEST
                );
            }

            return null;
        }

        return staffRepository.findById(staffId)
                .orElseThrow(() -> new AppException(
                        "Check-in staff not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

    private StaffEntity resolveCheckedOutBy(AttendanceDto dto) {
        Long staffId = dto.getCheckedOutBy() != null
                ? dto.getCheckedOutBy().getId()
                : null;

        if (staffId == null) {
            if (dto.getCheckOutTime() != null) {
                throw new AppException(
                        "Check-out staff ID is required when check-out time is recorded",
                        HttpStatus.BAD_REQUEST
                );
            }

            return null;
        }

        return staffRepository.findById(staffId)
                .orElseThrow(() -> new AppException(
                        "Check-out staff not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

}