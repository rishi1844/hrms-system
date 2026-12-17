package com.hrms_backend.DTO;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record ReportQuery(
        Long employeeId,
        Long departmentId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        Integer year,
        Integer month,
        String status,
        Integer page,
        Integer size,
        String sort
) {
}
