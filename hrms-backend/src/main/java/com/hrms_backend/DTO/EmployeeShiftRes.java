package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
public class EmployeeShiftRes {

    private Long id;

    private Long employeeId;

    private String employeeName;

    private Long shiftId;

    private String shiftName;

    private LocalTime shiftStartTime;

    private LocalTime shiftEndTime;

    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private Long assignedById;

    private String assignedByName;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}