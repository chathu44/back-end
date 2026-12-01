package com.bit.backend.services;

import com.bit.backend.dtos.ChildDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ChildServiceI {
    ChildDto addChild(ChildDto childDto);

    List<ChildDto> getAllChildren();

    Page<ChildDto> getChildrenPage(int page, int size);

    ChildDto getChildById(long id);

    ChildDto updateChild(long id, ChildDto childDto);

    ChildDto deleteChild(long id);
}
