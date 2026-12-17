package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@Setter
public class AttendanceGenerationRes {

    private LocalDate attendanceDate;

    private Long totalEmployees = 0L;

    private Long generatedRecords = 0L;

    private Long updatedRecords = 0L;

    private Long skippedRecords = 0L;

    private Long failedRecords = 0L;

    private Map<Long, String> failures =
            new LinkedHashMap<>();
}