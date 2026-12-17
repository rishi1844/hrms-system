package com.hrms_backend.DTO;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.DayOfWeek;
import java.util.Set;

@Getter
@Setter
public class WorkPolicyReq {

    @NotNull(message = "Leave year is required")
    @Min(value = 2000, message = "Invalid leave year")
    @Max(value = 9999, message = "Invalid leave year")
    private Integer leaveYear;

    @NotNull(message = "Weekly off days are required")
    @Size(max = 6, message = "At least one working day is required")
    private Set<@NotNull DayOfWeek> weeklyOffDays;

    @NotNull(message = "Exclude holidays status is required")
    private Boolean excludeHolidays;

    @NotNull(message = "Exclude weekly offs status is required")
    private Boolean excludeWeeklyOffs;
}