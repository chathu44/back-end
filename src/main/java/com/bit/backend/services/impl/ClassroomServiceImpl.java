package com.bit.backend.services.impl;

import com.bit.backend.dtos.ClassroomDto;
import com.bit.backend.entities.ClassroomEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.ClassroomMapper;
import com.bit.backend.repositories.ClassroomRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.services.ClassroomServiceI;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ClassroomServiceImpl implements ClassroomServiceI {

    private final ClassroomRepository classroomRepository;
    private final StatusRepository statusRepository;
    private final ClassroomMapper classroomMapper;

    public ClassroomServiceImpl(
            ClassroomRepository classroomRepository,
            StatusRepository statusRepository,
            ClassroomMapper classroomMapper) {
        this.classroomRepository = classroomRepository;
        this.statusRepository = statusRepository;
        this.classroomMapper = classroomMapper;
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

    @Override
    @Transactional
    public ClassroomDto addClassroom(ClassroomDto classroomDto) {
        validateClassroom(classroomDto);
        StatusEntity status = resolveStatus(classroomDto);

        ClassroomEntity entity =
                classroomMapper.toClassroomEntity(classroomDto);

        entity.setId(null);
        entity.setUpdatedBy(null);
        entity.setUpdatedDate(null);
        entity.setStatus(status);

        ClassroomEntity saved = classroomRepository.save(entity);

        if (saved.getRoomCode() == null || saved.getRoomCode().isBlank()) {
            saved.setRoomCode("RM-" + saved.getId());
            saved = classroomRepository.save(saved);
        }

        return classroomMapper.toClassroomDto(saved);
    }

    @Override
    public List<ClassroomDto> getAllClassrooms() {
        return classroomMapper.toClassroomDtoList(
                classroomRepository.findAll()
        );
    }

    @Override
    public Page<ClassroomDto> getClassroomsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return classroomRepository.findAll(pageable).map(classroomMapper::toClassroomDto);
    }

    @Override
    public ClassroomDto getClassroomById(long id) {
        ClassroomEntity entity = classroomRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Classroom not found",
                        HttpStatus.NOT_FOUND
                ));

        return classroomMapper.toClassroomDto(entity);
    }

    @Override
    @Transactional
    public ClassroomDto updateClassroom(
            long id, ClassroomDto classroomDto) {
        validateClassroom(classroomDto);
        ClassroomEntity existing = classroomRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Classroom not found",
                        HttpStatus.NOT_FOUND
                ));

        StatusEntity status = resolveStatus(classroomDto);

        existing.setRoomName(classroomDto.getRoomName());
        existing.setAgeGroup(classroomDto.getAgeGroup());
        existing.setCapacity(classroomDto.getCapacity());
        existing.setFloor(classroomDto.getFloor());
        existing.setStatus(status);

        if (classroomDto.getRoomCode() != null
                && !classroomDto.getRoomCode().isBlank()) {
            existing.setRoomCode(classroomDto.getRoomCode());
        }

        return classroomMapper.toClassroomDto(
                classroomRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public ClassroomDto deleteClassroom(long id) {
        ClassroomEntity existing = classroomRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Classroom not found",
                        HttpStatus.NOT_FOUND
                ));

        ClassroomDto dto = classroomMapper.toClassroomDto(existing);

        classroomRepository.delete(existing);

        return dto;
    }

    private void validateClassroom(ClassroomDto dto) {
        dto.setRoomName(requiredText(dto.getRoomName(), 2, 100, "Classroom name"));
        if (dto.getCapacity() == null || dto.getCapacity() < 1 || dto.getCapacity() > 200) {
            throw new AppException("Classroom capacity must be between 1 and 200 children.", HttpStatus.BAD_REQUEST);
        }
        dto.setRoomCode(optionalText(dto.getRoomCode(), 50, "Room code"));
        dto.setAgeGroup(optionalText(dto.getAgeGroup(), 50, "Age group"));
        dto.setFloor(optionalText(dto.getFloor(), 20, "Floor"));
    }

    private StatusEntity resolveStatus(ClassroomDto classroomDto) {
        if (classroomDto.getStatus() == null
                || classroomDto.getStatus().getId() == null) {
            throw new AppException(
                    "Status is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return statusRepository.findById(classroomDto.getStatus().getId())
                .orElseThrow(() -> new AppException(
                        "Status not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

}
