package com.bit.backend.services.impl;

import com.bit.backend.dtos.PrivilegeGroupDto;
import com.bit.backend.entities.PrivilegeGroup;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.PrivilegeGroupMapper;
import com.bit.backend.repositories.PrivilegeGroupRepository;
import com.bit.backend.services.PrivilegeGroupServiceI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PrivilegeGroupService implements PrivilegeGroupServiceI {

    private final PrivilegeGroupRepository privilegeGroupRepository;
    private final PrivilegeGroupMapper privilegeGroupMapper;

    public PrivilegeGroupService(PrivilegeGroupRepository privilegeGroupRepository,
                                 PrivilegeGroupMapper privilegeGroupMapper) {
        this.privilegeGroupRepository = privilegeGroupRepository;
        this.privilegeGroupMapper = privilegeGroupMapper;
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
    public List<PrivilegeGroupDto> getPrivilegeGroups() {
        return privilegeGroupMapper.toPrivilegeGroupList(privilegeGroupRepository.getActivePrivilegeGroups());
    }

    @Override
    public Page<PrivilegeGroupDto> getPrivilegeGroupsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return privilegeGroupRepository.findByStatus(1, pageable).map(privilegeGroupMapper::toPrivilegeGroupDto);
    }

    @Override
    @Transactional
    public PrivilegeGroupDto addPrivilegeGroup(PrivilegeGroupDto privilegeGroupDto) {
        validateGroup(privilegeGroupDto);
        String groupName = privilegeGroupDto.getGroupName();
        if (privilegeGroupRepository.existsByGroupNameIgnoreCaseAndStatus(groupName, 1)) {
            throw new AppException("Privilege group already exists.", HttpStatus.CONFLICT);
        }

        privilegeGroupDto.setStatus(1);
        PrivilegeGroup privilegeGroup = privilegeGroupMapper.toPrivilegeGroup(privilegeGroupDto);
        PrivilegeGroup saved = privilegeGroupRepository.save(privilegeGroup);
        return privilegeGroupMapper.toPrivilegeGroupDto(saved);
    }

    @Override
    @Transactional
    public PrivilegeGroupDto updatePrivilegeGroup(long id, PrivilegeGroupDto privilegeGroupDto) {
        validateGroup(privilegeGroupDto);
        PrivilegeGroup privilegeGroup = privilegeGroupRepository.findById(id)
                .orElseThrow(() -> new AppException("Privilege group not found.", HttpStatus.NOT_FOUND));

        if (privilegeGroupRepository.existsByGroupNameIgnoreCaseAndStatusAndIdNot(
                privilegeGroupDto.getGroupName(), 1, id)) {
            throw new AppException("Another active privilege group already uses this name.", HttpStatus.CONFLICT);
        }

        privilegeGroup.setGroupName(privilegeGroupDto.getGroupName());
        privilegeGroup.setGroupDescription(privilegeGroupDto.getGroupDescription());

        PrivilegeGroup saved = privilegeGroupRepository.save(privilegeGroup);
        return privilegeGroupMapper.toPrivilegeGroupDto(saved);
    }

    private void validateGroup(PrivilegeGroupDto dto) {
        if (dto == null) {
            throw new AppException("Privilege group details are required.", HttpStatus.BAD_REQUEST);
        }
        dto.setGroupName(requiredText(dto.getGroupName(), 2, 80, "Group name"));
        dto.setGroupDescription(optionalText(dto.getGroupDescription(), 255, "Group description"));
    }

    @Override
    @Transactional
    public PrivilegeGroupDto deletePrivilegeGroup(long id) {
        PrivilegeGroup privilegeGroup = privilegeGroupRepository.findById(id)
                .orElseThrow(() -> new AppException("Privilege Group Not Exists", HttpStatus.NOT_FOUND));

        privilegeGroup.setStatus(0);
        PrivilegeGroup saved = privilegeGroupRepository.save(privilegeGroup);
        return privilegeGroupMapper.toPrivilegeGroupDto(saved);
    }

}
