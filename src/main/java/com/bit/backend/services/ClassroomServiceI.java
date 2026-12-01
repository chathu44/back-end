package com.bit.backend.services;

import com.bit.backend.dtos.ClassroomDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface ClassroomServiceI {
    ClassroomDto addClassroom(ClassroomDto classroomDto);

    List<ClassroomDto> getAllClassrooms();

    Page<ClassroomDto> getClassroomsPage(int page, int size);

    ClassroomDto getClassroomById(long id);

    ClassroomDto updateClassroom(long id, ClassroomDto classroomDto);

    ClassroomDto deleteClassroom(long id);
}
