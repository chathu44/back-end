package com.bit.backend.services;

import com.bit.backend.dtos.IncidentDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface IncidentServiceI {

    IncidentDto addIncident(IncidentDto incidentDto);

    List<IncidentDto> getAllIncidents();

    Page<IncidentDto> getIncidentsPage(int page, int size);

    IncidentDto getIncidentById(long id);

    IncidentDto updateIncident(long id, IncidentDto incidentDto);

    IncidentDto deleteIncident(long id);
}