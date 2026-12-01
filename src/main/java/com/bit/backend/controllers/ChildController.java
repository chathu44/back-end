package com.bit.backend.controllers;

import com.bit.backend.dtos.ApiListResponse;
import com.bit.backend.dtos.ChildDto;
import com.bit.backend.services.ChildMedicalAttachmentStorageService;
import com.bit.backend.services.ChildPhotoStorageService;
import com.bit.backend.services.ChildServiceI;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ChildController {

    private final ChildServiceI childServiceI;
    private final ChildPhotoStorageService childPhotoStorageService;
    private final ChildMedicalAttachmentStorageService childMedicalAttachmentStorageService;

    public ChildController(
            ChildServiceI childServiceI,
            ChildPhotoStorageService childPhotoStorageService,
            ChildMedicalAttachmentStorageService childMedicalAttachmentStorageService) {
        this.childServiceI = childServiceI;
        this.childPhotoStorageService = childPhotoStorageService;
        this.childMedicalAttachmentStorageService = childMedicalAttachmentStorageService;
    }

    @GetMapping("/child")
    public ResponseEntity<ApiListResponse<ChildDto>> getAllChildren(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        if (page == null && size == null) {
            return ResponseEntity.ok(ApiListResponse.of(childServiceI.getAllChildren()));
        }

        int pageNo = page == null ? 0 : page;
        int pageSize = size == null ? 5 : size;
        Page<ChildDto> result = childServiceI.getChildrenPage(pageNo, pageSize);

        return ResponseEntity.ok(ApiListResponse.ofPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }


    @GetMapping("/child/{id}")
    public ResponseEntity<ApiListResponse<ChildDto>> getChildById(@PathVariable long id) {
        return ResponseEntity.ok(ApiListResponse.ofOne(childServiceI.getChildById(id)));
    }

    @PostMapping(
            value = "/child/upload-photo",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadChildPhoto(
            @RequestParam("file") MultipartFile file) {
        String photoUrl = childPhotoStorageService.save(file);
        return ResponseEntity.ok(Map.of("photoUrl", photoUrl));
    }

    @PostMapping(
            value = "/child/upload-medical-attachment",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, String>> uploadChildMedicalAttachment(
            @RequestParam("file") MultipartFile file) {
        String filename = childMedicalAttachmentStorageService.save(file);
        String medicalNotes = "/api/v1/child/medical-attachment/" + filename;
        return ResponseEntity.ok(Map.of("medicalNotes", medicalNotes));
    }

    @GetMapping("/child/medical-attachment/{filename:.+}")
    public ResponseEntity<Resource> downloadChildMedicalAttachment(
            @PathVariable String filename) {
        Resource resource = childMedicalAttachmentStorageService.loadAsResource(filename);
        String originalFilename = childMedicalAttachmentStorageService.getOriginalFilename(filename);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(originalFilename, StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .body(resource);
    }

    @PostMapping("/child")
    public ResponseEntity<ApiListResponse<ChildDto>> addChild(@RequestBody ChildDto childDto) {
        ChildDto created = childServiceI.addChild(childDto);
        return ResponseEntity
                .created(URI.create("/api/v1/child/" + created.getId()))
                .body(ApiListResponse.ofOne(created));
    }

    @PutMapping("/child/{id}")
    public ResponseEntity<ApiListResponse<ChildDto>> updateChild(
            @PathVariable long id,
            @RequestBody ChildDto childDto) {
        return ResponseEntity.ok(ApiListResponse.ofOne(childServiceI.updateChild(id, childDto)));
    }

    @DeleteMapping("/child/{id}")
    public ResponseEntity<ApiListResponse<ChildDto>> deleteChild(@PathVariable long id) {
        return ResponseEntity.ok(ApiListResponse.ofOne(childServiceI.deleteChild(id)));
    }
}
