package com.hrms_backend.DTO;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class EmployeeShiftEndReq {

    @NotNull
    private LocalDate effectiveTo;
}