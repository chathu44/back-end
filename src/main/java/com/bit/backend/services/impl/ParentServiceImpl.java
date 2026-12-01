package com.bit.backend.services.impl;


import com.bit.backend.dtos.ParentDto;
import com.bit.backend.entities.ParentEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.ParentMapper;
import com.bit.backend.repositories.ChildRepository;
import com.bit.backend.repositories.ParentRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.services.ParentServiceI;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class ParentServiceImpl implements ParentServiceI {

    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("^[\\p{L}\\p{M}][\\p{L}\\p{M}\\s.'’\\-]*$");
    private static final Pattern SRI_LANKAN_PHONE_PATTERN = Pattern.compile("^(?:0[1-9]\\d{8}|\\+94[1-9]\\d{8}|94[1-9]\\d{8})$");
    private static final Pattern NIC_PATTERN = Pattern.compile("^(?:\\d{9}[vVxX]|\\d{12})$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?(?:\\.[A-Z0-9](?:[A-Z0-9-]{0,61}[A-Z0-9])?)+$", Pattern.CASE_INSENSITIVE);
    private final ParentRepository parentRepository;
    private final StatusRepository statusRepository;
    private final ChildRepository childRepository;
    private final ParentMapper parentMapper;

    public ParentServiceImpl(ParentRepository parentRepository, StatusRepository statusRepository, ChildRepository childRepository, ParentMapper parentMapper) {
        this.parentRepository = parentRepository;
        this.statusRepository = statusRepository;
        this.childRepository = childRepository;
        this.parentMapper = parentMapper;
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

    private static String optionalSriLankanPhone(String value, String label) {
        if (value == null || value.isBlank()) return null;
        return sriLankanPhone(value, label);
    }

    private static String optionalEmail(String value, int max, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) return null;
        if (text.length() > max || !EMAIL_PATTERN.matcher(text).matches()) {
            throw invalid("Enter a valid " + label + " address of at most " + max + " characters.");
        }
        return text;
    }

    private static String optionalNic(String value, String label) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) return null;
        if (!NIC_PATTERN.matcher(text).matches()) {
            throw invalid(label + " must be 9 digits followed by V/X or 12 digits.");
        }
        return text;
    }

    @Override
    @Transactional
    public ParentDto addParent(ParentDto parentDto) {
        validateParent(parentDto);
        StatusEntity status = resolveStatus(parentDto);
        ParentEntity entity = parentMapper.toParent(parentDto);
        entity.setId(null);
        entity.setStatus(status);

        ParentEntity saved = parentRepository.save(entity);
        if (saved.getParentCode() == null || saved.getParentCode().isBlank()) {
            saved.setParentCode("PAR-" + saved.getId());
            saved = parentRepository.save(saved);
        }
        return parentMapper.toParentDto(saved);
    }

    @Override
    public List<ParentDto> getAllParents() {
        return parentMapper.toParentDtoList(parentRepository.findAll());
    }

    @Override
    public Page<ParentDto> getParentsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return parentRepository.findAll(pageable).map(parentMapper::toParentDto);
    }

    @Override
    public ParentDto getParentById(long id) {
        ParentEntity entity = parentRepository.findById(id).orElseThrow(() -> new AppException("Parent not found", HttpStatus.NOT_FOUND));
        return parentMapper.toParentDto(entity);
    }

    @Override
    @Transactional
    public ParentDto updateParent(long id, ParentDto parentDto) {
        validateParent(parentDto);
        ParentEntity existing = parentRepository.findById(id).orElseThrow(() -> new AppException("Parent not found", HttpStatus.NOT_FOUND));

        StatusEntity status = resolveStatus(parentDto);
        existing.setFullName(parentDto.getFullName());
        existing.setRelationship(parentDto.getRelationship());
        existing.setPhone(parentDto.getPhone());
        existing.setAlternatePhone(parentDto.getAlternatePhone());
        existing.setEmail(parentDto.getEmail());
        existing.setNic(parentDto.getNic());
        existing.setAddress(parentDto.getAddress());
        existing.setWorkplace(parentDto.getWorkplace());
        existing.setStatus(status);
        if (parentDto.getParentCode() != null && !parentDto.getParentCode().isBlank()) {
            existing.setParentCode(parentDto.getParentCode());
        }

        return parentMapper.toParentDto(parentRepository.save(existing));
    }

    @Override
    @Transactional
    public ParentDto deleteParent(long id) {
        ParentEntity existing = parentRepository.findById(id).orElseThrow(() -> new AppException("Parent not found", HttpStatus.NOT_FOUND));
        long childCount = childRepository.countChildrenByParentId(id);
        if (childCount > 0) {
            throw new AppException("This parent has registered children. " + "Please deactivate the parent instead.", HttpStatus.CONFLICT);
        }
        ParentDto dto = parentMapper.toParentDto(existing);
        try {
            parentRepository.delete(existing);
            parentRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new AppException("This parent is linked to other records " + "and cannot be deleted. Please deactivate the parent instead.", HttpStatus.CONFLICT);
        }
        return dto;
    }

    private void validateParent(ParentDto dto) {
        dto.setFullName(personName(dto.getFullName(), 150, "Parent / guardian name"));
        dto.setPhone(sriLankanPhone(dto.getPhone(), "phone"));
        dto.setAlternatePhone(optionalSriLankanPhone(dto.getAlternatePhone(), "alternate phone"));
        dto.setEmail(optionalEmail(dto.getEmail(), 100, "email"));
        dto.setNic(optionalNic(dto.getNic(), "NIC"));
        dto.setRelationship(optionalText(dto.getRelationship(), 30, "Relationship"));
        dto.setAddress(optionalText(dto.getAddress(), 255, "Address"));
        dto.setWorkplace(optionalText(dto.getWorkplace(), 100, "Workplace"));
        dto.setParentCode(optionalText(dto.getParentCode(), 50, "Parent code"));
    }

    private StatusEntity resolveStatus(ParentDto parentDto) {
        if (parentDto.getStatus() == null || parentDto.getStatus().getId() == null) {
            throw new AppException("Status is required", HttpStatus.BAD_REQUEST);
        }
        return statusRepository.findById(parentDto.getStatus().getId()).orElseThrow(() -> new AppException("Status not found", HttpStatus.BAD_REQUEST));
    }

}
