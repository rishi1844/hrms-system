package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.AttendanceDayType;
import com.hrms_backend.Entity.AttendanceRecordSource;
import com.hrms_backend.Entity.LeaveType;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class CheckInRes {

    private Long id;

    private Long employeeId;

    private String employeeName;

    private Long shiftId;

    private String shiftName;

    private Long leaveId;

    private LeaveType leaveType;

    private Long holidayId;

    private String holidayName;

    private LocalDate attendanceDate;

    private LocalDateTime checkIn;

    private LocalDateTime checkOut;

    private AttendenceStatus status;

    private AttendanceDayType dayType;

    private AttendanceRecordSource recordSource;

    private Long workingMinutes;

    private Long lateMinutes;

    private Long earlyDepartureMinutes;

    private Long overtimeMinutes;

    private Boolean lateArrival;

    private String remark;
}