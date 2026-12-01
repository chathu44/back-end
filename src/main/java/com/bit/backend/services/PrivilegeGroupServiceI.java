package com.bit.backend.services;

import com.bit.backend.dtos.PrivilegeGroupDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface PrivilegeGroupServiceI {
    List<PrivilegeGroupDto> getPrivilegeGroups();

    Page<PrivilegeGroupDto> getPrivilegeGroupsPage(int page, int size);

    PrivilegeGroupDto addPrivilegeGroup(PrivilegeGroupDto privilegeGroupDto);

    PrivilegeGroupDto updatePrivilegeGroup(long id, PrivilegeGroupDto privilegeGroupDto);

    PrivilegeGroupDto deletePrivilegeGroup(long id);
}
