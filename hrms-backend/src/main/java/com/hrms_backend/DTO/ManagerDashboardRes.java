package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record ManagerDashboardRes(LocalDate date, Team team, AttendanceOverviewRes todayAttendance,
                                  List<EmployeeDirectoryRes> employeesOnLeave, List<LeaveRecord> upcomingLeaves) {

    public record Team(long totalMembers, long activeMembers, long inactiveMembers,
                       List<EmployeeDirectoryRes> reportingEmployees) {
    }

    public record AttendanceRecord(Long id, Long employeeId, String employeeName, LocalDate date,
                                   AttendenceStatus status, LocalDateTime checkIn, LocalDateTime checkOut,
                                   Long workingMinutes) {
    }

    public record LeaveRecord(Long id, Long employeeId, String employeeName, LocalDate startDate, LocalDate endDate,
                              LeaveStatus status) {
    }
}
