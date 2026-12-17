package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalTime;
import java.time.LocalDateTime;

@Getter
@Setter
public class ShiftRes {

    private Long id;

    private String name;

    private String description;

    private LocalTime startTime;

    private LocalTime endTime;

    private Integer breakMinutes;

    private Long scheduledWorkingMinutes;

    private Long attendancePolicyId;

    private String attendancePolicyName;

    private Boolean active;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}