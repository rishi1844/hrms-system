package com.hrms_backend.DTO;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class MonthlyAttendanceSummaryRes {

    private Long employeeId;

    private String employeeName;

    private Integer year;

    private Integer month;

    private Long totalAttendanceRecords;

    private Long presentDays;

    private Long lateDays;

    private Long halfDays;

    private Long absentDays;

    private Long leaveDays;

    private Long paidLeaveDays;

    private Long unpaidLeaveDays;

    private Long holidays;

    private Long weeklyOffs;

    private Long holidayWorkedDays;

    private Long weeklyOffWorkedDays;

    private Long missingCheckOutDays;

    private Long inProgressDays;

    private Long totalWorkingMinutes;

    private Long totalOvertimeMinutes;

    private Long totalLateMinutes;

    private Long totalEarlyDepartureMinutes;

    private BigDecimal attendanceEquivalentDays;
}