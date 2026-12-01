package com.bit.backend.services;

import com.bit.backend.dtos.AttendanceDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface AttendanceServiceI {

    AttendanceDto addAttendance(AttendanceDto attendanceDto);

    List<AttendanceDto> getAllAttendances();

    Page<AttendanceDto> getAttendancesPage(int page, int size);

    AttendanceDto getAttendanceById(long id);

    AttendanceDto updateAttendance(long id, AttendanceDto attendanceDto);

    AttendanceDto deleteAttendance(long id);
}