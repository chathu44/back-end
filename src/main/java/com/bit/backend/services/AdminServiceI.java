package com.bit.backend.services;

import com.bit.backend.dtos.AdminDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface AdminServiceI {

    AdminDto addAdmin(AdminDto adminDto);

    List<AdminDto> getAllAdmins();

    Page<AdminDto> getAdminsPage(int page, int size);

    AdminDto getAdminById(long id);

    AdminDto updateAdmin(long id, AdminDto adminDto);

    AdminDto deleteAdmin(long id);
}