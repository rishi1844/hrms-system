package com.hrms_backend.DTO;

import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.LeaveType;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class LeaveRes {

    private Long id;

    private Long employeeId;

    private String employeeName;

    private LeaveType leaveType;

    private LocalDate startDate;

    private LocalDate endDate;

    private Integer chargeableDays;

    private String reason;

    private LeaveStatus status;

    private LocalDate appliedAt;

    private String rejectionReason;
}