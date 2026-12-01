package com.bit.backend.controllers;

import com.bit.backend.dtos.ApiListResponse;
import com.bit.backend.dtos.ParentDto;
import com.bit.backend.services.ParentServiceI;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1")
public class ParentController {

    private final ParentServiceI parentServiceI;

    public ParentController(ParentServiceI parentServiceI) {
        this.parentServiceI = parentServiceI;
    }

    @GetMapping("/parent")
    public ResponseEntity<ApiListResponse<ParentDto>> getAllParents(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        if (page == null && size == null) {
            return ResponseEntity.ok(ApiListResponse.of(parentServiceI.getAllParents()));
        }
        int pageNo = page == null ? 0 : page;
        int pageSize = size == null ? 5 : size;
        Page<ParentDto> result = parentServiceI.getParentsPage(pageNo, pageSize);
        return ResponseEntity.ok(ApiListResponse.ofPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }

    @GetMapping("/parent/{id}")
    public ResponseEntity<ApiListResponse<ParentDto>> getParentById(@PathVariable long id) {
        return ResponseEntity.ok(ApiListResponse.ofOne(parentServiceI.getParentById(id)));
    }

    @PostMapping("/parent")
    public ResponseEntity<ApiListResponse<ParentDto>> addParent(@RequestBody ParentDto parentDto) {
        ParentDto created = parentServiceI.addParent(parentDto);
        return ResponseEntity.created(URI.create("/api/v1/parent/" + created.getId()))
                .body(ApiListResponse.ofOne(created));
    }

    @PutMapping("/parent/{id}")
    public ResponseEntity<ApiListResponse<ParentDto>> updateParent(
            @PathVariable long id,
            @RequestBody ParentDto parentDto) {
        return ResponseEntity.ok(ApiListResponse.ofOne(parentServiceI.updateParent(id, parentDto)));
    }

    @DeleteMapping("/parent/{id}")
    public ResponseEntity<ApiListResponse<ParentDto>> deleteParent(@PathVariable long id) {
        return ResponseEntity.ok(ApiListResponse.ofOne(parentServiceI.deleteParent(id)));
    }
}
