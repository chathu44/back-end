package com.bit.backend.services.impl;


import com.bit.backend.dtos.ChildDto;
import com.bit.backend.entities.ChildEntity;
import com.bit.backend.entities.ParentEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.ChildMapper;
import com.bit.backend.repositories.ChildRepository;
import com.bit.backend.repositories.ParentRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.services.ChildServiceI;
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
public class ChildServiceImpl implements ChildServiceI {

    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("^[\\p{L}\\p{M}][\\p{L}\\p{M}\\s.'’\\-]*$");
    private final ChildRepository childRepository;
    private final ParentRepository parentRepository;
    private final StatusRepository statusRepository;
    private final ChildMapper childMapper;

    public ChildServiceImpl(ChildRepository childRepository,
                            ParentRepository parentRepository,
                            StatusRepository statusRepository,
                            ChildMapper childMapper) {
        this.childRepository = childRepository;
        this.parentRepository = parentRepository;
        this.statusRepository = statusRepository;
        this.childMapper = childMapper;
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
    public ChildDto addChild(ChildDto childDto) {
        validateChild(childDto);
        ParentEntity parent = resolveParent(childDto);
        StatusEntity status = resolveStatus(childDto);
        ChildEntity entity = childMapper.toChildEntity(childDto);
        entity.setId(null);
        entity.setParent(parent);
        entity.setStatus(status);

        ChildEntity saved = childRepository.save(entity);
        if (saved.getChildCode() == null || saved.getChildCode().isBlank()) {
            saved.setChildCode("CHD-" + saved.getId());
            saved = childRepository.save(saved);
        }
        return childMapper.toChildDto(saved);
    }

    @Override
    public List<ChildDto> getAllChildren() {
        return childMapper.toChildDtoList(childRepository.findAll());
    }

    @Override
    public Page<ChildDto> getChildrenPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return childRepository.findAll(pageable).map(childMapper::toChildDto);
    }

    @Override
    public ChildDto getChildById(long id) {
        ChildEntity entity = childRepository.findById(id)
                .orElseThrow(() -> new AppException("Child not found", HttpStatus.NOT_FOUND));
        return childMapper.toChildDto(entity);
    }

    @Override
    @Transactional
    public ChildDto updateChild(long id, ChildDto childDto) {
        validateChild(childDto);
        ChildEntity existing = childRepository.findById(id)
                .orElseThrow(() -> new AppException("Child not found", HttpStatus.NOT_FOUND));

        ParentEntity parent = resolveParent(childDto);
        StatusEntity status = resolveStatus(childDto);
        existing.setFirstName(childDto.getFirstName());
        existing.setLastName(childDto.getLastName());
        existing.setDateOfBirth(childDto.getDateOfBirth());
        existing.setGender(childDto.getGender());
        existing.setBloodGroup(childDto.getBloodGroup());
        existing.setAllergies(childDto.getAllergies());
        existing.setMedicalNotes(childDto.getMedicalNotes());
        existing.setPhotoUrl(childDto.getPhotoUrl());
        existing.setParent(parent);
        existing.setStatus(status);
        if (childDto.getChildCode() != null && !childDto.getChildCode().isBlank()) {
            existing.setChildCode(childDto.getChildCode());
        }

        return childMapper.toChildDto(childRepository.save(existing));
    }

    @Override
    @Transactional
    public ChildDto deleteChild(long id) {
        ChildEntity existing = childRepository.findById(id)
                .orElseThrow(() -> new AppException("Child not found", HttpStatus.NOT_FOUND));
        ChildDto dto = childMapper.toChildDto(existing);
        childRepository.delete(existing);
        return dto;
    }

    private void validateChild(ChildDto dto) {
        dto.setFirstName(personName(dto.getFirstName(), 80, "Child first name"));
        dto.setLastName(personName(dto.getLastName(), 80, "Child last name"));
        notFuture(requiredDate(dto.getDateOfBirth(), "Date of birth"), "Date of birth");
        String gender = dto.getGender() == null ? "" : dto.getGender().trim();
        if (!List.of("Male", "Female", "Other").contains(gender)) {
            throw new AppException("Select a valid child gender.", HttpStatus.BAD_REQUEST);
        }
        dto.setGender(gender);
        String bloodGroup = dto.getBloodGroup() == null ? "" : dto.getBloodGroup().trim();
        if (!bloodGroup.isEmpty() && !List.of("A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-").contains(bloodGroup)) {
            throw new AppException("Select a valid blood group.", HttpStatus.BAD_REQUEST);
        }
        dto.setBloodGroup(bloodGroup);
        dto.setAllergies(optionalText(dto.getAllergies(), 255, "Allergy details"));
        dto.setMedicalNotes(optionalText(dto.getMedicalNotes(), 5000, "Medical note attachment path / notes"));
        dto.setPhotoUrl(optionalText(dto.getPhotoUrl(), 10000, "Child photo path"));
        dto.setChildCode(optionalText(dto.getChildCode(), 50, "Child code"));
    }

    private ParentEntity resolveParent(ChildDto childDto) {
        if (childDto.getParent() == null || childDto.getParent().getId() == null) {
            throw new AppException("Parent is required", HttpStatus.BAD_REQUEST);
        }
        return parentRepository.findById(childDto.getParent().getId())
                .orElseThrow(() -> new AppException("Parent not found", HttpStatus.BAD_REQUEST));
    }

    private StatusEntity resolveStatus(ChildDto childDto) {
        if (childDto.getStatus() == null || childDto.getStatus().getId() == null) {
            throw new AppException("Status is required", HttpStatus.BAD_REQUEST);
        }
        return statusRepository.findById(childDto.getStatus().getId())
                .orElseThrow(() -> new AppException("Status not found", HttpStatus.BAD_REQUEST));
    }

}
