package com.bit.backend.controllers;

import com.bit.backend.dtos.ApiListResponse;
import com.bit.backend.dtos.IncidentDto;
import com.bit.backend.services.IncidentServiceI;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;


@RestController
@RequestMapping("/api/v1")
public class IncidentController {

    private final IncidentServiceI incidentServiceI;

    public IncidentController(IncidentServiceI incidentServiceI) {
        this.incidentServiceI = incidentServiceI;
    }

    @GetMapping("/incident")
    public ResponseEntity<ApiListResponse<IncidentDto>> getAllIncidents(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        if (page == null && size == null) {
            return ResponseEntity.ok(ApiListResponse.of(incidentServiceI.getAllIncidents()));
        }
        int pageNo = page == null ? 0 : page;
        int pageSize = size == null ? 5 : size;
        Page<IncidentDto> result = incidentServiceI.getIncidentsPage(pageNo, pageSize);
        return ResponseEntity.ok(ApiListResponse.ofPage(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages()));
    }

    @GetMapping("/incident/{id}")
    public ResponseEntity<ApiListResponse<IncidentDto>> getIncidentById(
            @PathVariable long id) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(incidentServiceI.getIncidentById(id))
        );
    }

    @PostMapping("/incident")
    public ResponseEntity<ApiListResponse<IncidentDto>> addIncident(
            @RequestBody IncidentDto incidentDto) {
        IncidentDto created = incidentServiceI.addIncident(incidentDto);

        return ResponseEntity
                .created(URI.create("/api/v1/incident/" + created.getId()))
                .body(ApiListResponse.ofOne(created));
    }

    @PutMapping("/incident/{id}")
    public ResponseEntity<ApiListResponse<IncidentDto>> updateIncident(
            @PathVariable long id,
            @RequestBody IncidentDto incidentDto) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(
                        incidentServiceI.updateIncident(id, incidentDto)
                )
        );
    }

    @DeleteMapping("/incident/{id}")
    public ResponseEntity<ApiListResponse<IncidentDto>> deleteIncident(
            @PathVariable long id) {
        return ResponseEntity.ok(
                ApiListResponse.ofOne(incidentServiceI.deleteIncident(id))
        );
    }
}