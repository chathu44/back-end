package com.bit.backend.controllers;

import com.bit.backend.dtos.ApiListResponse;
import com.bit.backend.dtos.ClassroomDto;
import com.bit.backend.services.ClassroomServiceI;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1")
public class ClassroomController {

    private final ClassroomServiceI classroomServiceI;

    public ClassroomController(ClassroomServiceI classroomServiceI) {
        this.classroomServiceI = classroomServiceI;
    }

    @GetMapping("/classroom")
    public ResponseEntity<ApiListResponse<ClassroomDto>> getAllClassrooms(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        if (page == null && size == null) {
            return ResponseEntity.ok(ApiListResponse.of(classroomServiceI.getAllClassrooms()));
        }
        int pageNo = page == null ? 0 : page;
        int pageSize = size == null ? 5 : size;
        Page<ClassroomDto> result = classroomServiceI.getClassroomsPage(pageNo, pageSize);
        return ResponseEntity.ok(ApiListResponse.ofPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }

    @GetMapping("/classroom/{id}")
    public ResponseEntity<ApiListResponse<ClassroomDto>> getClassroomById(
            @PathVariable long id) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(
                        classroomServiceI.getClassroomById(id)
                )
        );
    }

    @PostMapping("/classroom")
    public ResponseEntity<ApiListResponse<ClassroomDto>> addClassroom(
            @RequestBody ClassroomDto classroomDto) {
        ClassroomDto created = classroomServiceI.addClassroom(classroomDto);

        return ResponseEntity
                .created(URI.create("/api/v1/classroom/" + created.getId()))
                .body(ApiListResponse.ofOne(created));
    }

    @PutMapping("/classroom/{id}")
    public ResponseEntity<ApiListResponse<ClassroomDto>> updateClassroom(
            @PathVariable long id,
            @RequestBody ClassroomDto classroomDto) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(
                        classroomServiceI.updateClassroom(id, classroomDto)
                )
        );
    }

    @DeleteMapping("/classroom/{id}")
    public ResponseEntity<ApiListResponse<ClassroomDto>> deleteClassroom(
            @PathVariable long id) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(
                        classroomServiceI.deleteClassroom(id)
                )
        );
    }
}
