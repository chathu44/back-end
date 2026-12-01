package com.bit.backend.controllers;

import com.bit.backend.dtos.ApiListResponse;
import com.bit.backend.dtos.PrivilegeGroupDto;
import com.bit.backend.services.PrivilegeGroupServiceI;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
public class PrivilegeGroupController {

    private final PrivilegeGroupServiceI privilegeGroupServiceI;

    public PrivilegeGroupController(PrivilegeGroupServiceI privilegeGroupServiceI) {
        this.privilegeGroupServiceI = privilegeGroupServiceI;
    }

    @GetMapping("/privilege-groups")
    public ResponseEntity<ApiListResponse<PrivilegeGroupDto>> getPrivilegeGroups(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        if (page == null && size == null) {
            return ResponseEntity.ok(ApiListResponse.of(privilegeGroupServiceI.getPrivilegeGroups()));
        }
        int pageNo = page == null ? 0 : page;
        int pageSize = size == null ? 5 : size;
        Page<PrivilegeGroupDto> result = privilegeGroupServiceI.getPrivilegeGroupsPage(pageNo, pageSize);
        return ResponseEntity.ok(ApiListResponse.ofPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }

    @PostMapping("/privilege-groups")
    public ResponseEntity<PrivilegeGroupDto> addPrivilegeGroup(@RequestBody PrivilegeGroupDto privilegeGroupDto) {
        PrivilegeGroupDto created = privilegeGroupServiceI.addPrivilegeGroup(privilegeGroupDto);
        return ResponseEntity.created(URI.create("/privilege-groups/" + created.getId())).body(created);
    }

    @PutMapping("/privilege-groups/{id}")
    public ResponseEntity<PrivilegeGroupDto> updatePrivilegeGroup(
            @PathVariable long id,
            @RequestBody PrivilegeGroupDto privilegeGroupDto) {
        return ResponseEntity.ok(privilegeGroupServiceI.updatePrivilegeGroup(id, privilegeGroupDto));
    }

    @DeleteMapping("/privilege-groups/{id}")
    public ResponseEntity<PrivilegeGroupDto> deletePrivilegeGroup(@PathVariable long id) {
        return ResponseEntity.ok(privilegeGroupServiceI.deletePrivilegeGroup(id));
    }
}
