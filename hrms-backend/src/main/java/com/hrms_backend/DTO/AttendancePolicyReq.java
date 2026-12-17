package com.hrms_backend.DTO;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AttendancePolicyReq {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    @Min(0)
    @Max(1440)
    private Integer lateGraceMinutes;

    @NotNull
    @Min(1)
    @Max(1440)
    private Integer minimumFullDayMinutes;

    @NotNull
    @Min(1)
    @Max(1440)
    private Integer minimumHalfDayMinutes;

    @NotNull
    private Boolean overtimeAllowed;

    @NotNull
    @Min(0)
    @Max(1440)
    private Integer minimumOvertimeMinutes;
}