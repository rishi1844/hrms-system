package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendenceStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AttendanceCalculationRes {

    private Long workingMinutes;

    private Long lateMinutes;

    private Long earlyDepartureMinutes;

    private Long overtimeMinutes;

    private Boolean lateArrival;

    private AttendenceStatus status;
}