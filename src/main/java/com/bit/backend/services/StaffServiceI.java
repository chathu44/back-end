package com.bit.backend.services;

import com.bit.backend.dtos.StaffDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface StaffServiceI {

    StaffDto addStaff(StaffDto staffDto);

    List<StaffDto> getAllStaff();

    Page<StaffDto> getStaffPage(int page, int size);

    StaffDto getStaffById(long id);

    StaffDto updateStaff(long id, StaffDto staffDto);

    StaffDto deleteStaff(long id);
}