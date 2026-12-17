package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendanceDayType;
import com.hrms_backend.Entity.EmployeeShift;
import com.hrms_backend.Entity.Holiday;
import com.hrms_backend.Entity.Leave;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AttendanceDayContext {

    private AttendanceDayType dayType;

    private EmployeeShift employeeShift;

    private Holiday holiday;

    private Leave approvedLeave;

    private Boolean weeklyOff;

    private Boolean chargeableLeaveDay;
}