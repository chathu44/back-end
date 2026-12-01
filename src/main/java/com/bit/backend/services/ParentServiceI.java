package com.bit.backend.services;

import com.bit.backend.dtos.ParentDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ParentServiceI {
    ParentDto addParent(ParentDto parentDto);

    List<ParentDto> getAllParents();

    Page<ParentDto> getParentsPage(int page, int size);

    ParentDto getParentById(long id);

    ParentDto updateParent(long id, ParentDto parentDto);

    ParentDto deleteParent(long id);
}
