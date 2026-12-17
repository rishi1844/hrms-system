package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.Set;

@Getter
@Setter
public class WorkPolicyRes {

    private Long id;

    private Integer leaveYear;

    private Set<DayOfWeek> weeklyOffDays;

    private Boolean excludeHolidays;

    private Boolean excludeWeeklyOffs;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}