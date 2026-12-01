package com.bit.backend.services;

import com.bit.backend.dtos.EnrollmentDto;
import org.springframework.data.domain.Page;

import java.util.List;

public interface EnrollmentServiceI {

    EnrollmentDto addEnrollment(EnrollmentDto enrollmentDto);

    List<EnrollmentDto> getAllEnrollments();

    Page<EnrollmentDto> getEnrollmentsPage(int page, int size);

    EnrollmentDto getEnrollmentById(long id);

    EnrollmentDto updateEnrollment(long id, EnrollmentDto enrollmentDto);

    void activateEnrollmentForPaidInvoice(long invoiceId);

    EnrollmentDto deleteEnrollment(long id);
}