package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class AttendancePolicyRes {

    private Long id;

    private String name;

    private Integer lateGraceMinutes;

    private Integer minimumFullDayMinutes;

    private Integer minimumHalfDayMinutes;

    private Boolean overtimeAllowed;

    private Integer minimumOvertimeMinutes;

    private Boolean active;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}