package com.bit.backend.services.impl;


import com.bit.backend.dtos.ProgramDto;
import com.bit.backend.entities.ProgramEntity;
import com.bit.backend.entities.StatusEntity;
import com.bit.backend.exceptions.AppException;
import com.bit.backend.mappers.ProgramMapper;
import com.bit.backend.repositories.ProgramRepository;
import com.bit.backend.repositories.StatusRepository;
import com.bit.backend.services.ProgramServiceI;
import jakarta.transaction.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class ProgramServiceImpl implements ProgramServiceI {

    private final ProgramRepository programRepository;
    private final StatusRepository statusRepository;
    private final ProgramMapper programMapper;

    public ProgramServiceImpl(
            ProgramRepository programRepository,
            StatusRepository statusRepository,
            ProgramMapper programMapper) {
        this.programRepository = programRepository;
        this.statusRepository = statusRepository;
        this.programMapper = programMapper;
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

    private static void optionalMoney(BigDecimal value, String label) {
        if (value == null) return;
        BigDecimal normalized = value.stripTrailingZeros();
        if (value.signum() < 0 || normalized.scale() > 2 || normalized.precision() - normalized.scale() > 8) {
            throw invalid(label + " must be non-negative and fit the supported amount format (maximum 2 decimal places).");
        }
    }

    @Override
    @Transactional
    public ProgramDto addProgram(ProgramDto programDto) {
        validateProgram(programDto);
        StatusEntity status = resolveStatus(programDto);

        ProgramEntity entity = programMapper.toProgramEntity(programDto);

        entity.setId(null);
        entity.setStatus(status);

        ProgramEntity saved = programRepository.save(entity);

        if (saved.getProgramCode() == null
                || saved.getProgramCode().isBlank()) {
            saved.setProgramCode("PRG-" + saved.getId());
            saved = programRepository.save(saved);
        }

        return programMapper.toProgramDto(saved);
    }

    @Override
    public List<ProgramDto> getAllPrograms() {
        return programMapper.toProgramDtoList(
                programRepository.findAll()
        );
    }

    @Override
    public Page<ProgramDto> getProgramsPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size < 1 ? 5 : Math.min(size, 50);
        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "id")
        );
        return programRepository.findAll(pageable).map(programMapper::toProgramDto);
    }

    @Override
    public ProgramDto getProgramById(long id) {
        ProgramEntity entity = programRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Program not found",
                        HttpStatus.NOT_FOUND
                ));

        return programMapper.toProgramDto(entity);
    }

    @Override
    @Transactional
    public ProgramDto updateProgram(long id, ProgramDto programDto) {
        validateProgram(programDto);
        ProgramEntity existing = programRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Program not found",
                        HttpStatus.NOT_FOUND
                ));

        StatusEntity status = resolveStatus(programDto);

        existing.setProgramName(programDto.getProgramName());
        existing.setDescription(programDto.getDescription());
        existing.setSessionStart(programDto.getSessionStart());
        existing.setSessionEnd(programDto.getSessionEnd());
        existing.setMonthlyFee(programDto.getMonthlyFee());
        existing.setStatus(status);

        if (programDto.getProgramCode() != null
                && !programDto.getProgramCode().isBlank()) {
            existing.setProgramCode(programDto.getProgramCode());
        }

        return programMapper.toProgramDto(
                programRepository.save(existing)
        );
    }

    @Override
    @Transactional
    public ProgramDto deleteProgram(long id) {
        ProgramEntity existing = programRepository.findById(id)
                .orElseThrow(() -> new AppException(
                        "Program not found",
                        HttpStatus.NOT_FOUND
                ));

        ProgramDto dto = programMapper.toProgramDto(existing);

        programRepository.delete(existing);

        return dto;
    }

    private void validateProgram(ProgramDto dto) {
        dto.setProgramName(requiredText(dto.getProgramName(), 2, 100, "Program name"));
        dto.setDescription(optionalText(dto.getDescription(), 255, "Program description"));
        dto.setProgramCode(optionalText(dto.getProgramCode(), 50, "Program code"));
        optionalMoney(dto.getMonthlyFee(), "Monthly fee");
        if ((dto.getSessionStart() == null) != (dto.getSessionEnd() == null)) {
            throw new AppException("Enter both session start and end times, or leave both blank.", HttpStatus.BAD_REQUEST);
        }
        if (dto.getSessionStart() != null && !dto.getSessionEnd().isAfter(dto.getSessionStart())) {
            throw new AppException("Session end time must be later than session start time.", HttpStatus.BAD_REQUEST);
        }
    }

    private StatusEntity resolveStatus(ProgramDto programDto) {
        if (programDto.getStatus() == null
                || programDto.getStatus().getId() == null) {
            throw new AppException(
                    "Status is required",
                    HttpStatus.BAD_REQUEST
            );
        }

        return statusRepository.findById(programDto.getStatus().getId())
                .orElseThrow(() -> new AppException(
                        "Status not found",
                        HttpStatus.BAD_REQUEST
                ));
    }

}
