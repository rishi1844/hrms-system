package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendanceDayType;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Entity.RegularizationType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record EmployeeDashboardRes(
        LocalDate date,
        Profile employee,
        EmployeeProfileDto.ShiftRef assignedShift,
        TodayAttendance todayAttendance,
        MonthlyAttendance monthlyAttendance,
        LeavePanel leave,
        List<Holiday> upcomingHolidays,
        List<LocalDate> upcomingWeeklyOffs,
        RegularizationPanel attendanceRegularizations,
        PayrollSummary latestFinalizedPayroll,
        List<NotificationRes> recentNotifications
) {
    public record Profile(Long employeeId, String employeeCode, String name, String photoUrl,
                          EmployeeProfileDto.DepartmentRef department, String designation,
                          EmployeeProfileDto.ManagerRef reportingManager) {
    }

    public record TodayAttendance(String status, AttendanceDayType dayType, LocalDateTime checkIn,
                                  LocalDateTime checkOut) {
    }

    public record MonthlyAttendance(int year, int month, long totalAttendanceRecords, long presentDays,
                                    long absentDays, long lateDays, long halfDays, long leaveDays,
                                    long totalWorkingMinutes, BigDecimal totalWorkingHours) {
    }

    public record LeavePanel(int balanceYear, List<LeaveBalance> balances, long pendingApplications,
                             List<LeaveRequest> recentRequests, List<LeaveRequest> recentPendingRequests) {
    }

    public record LeaveBalance(LeaveType leaveType, int totalLeaves, int usedLeaves,
                               int pendingLeaves, int availableLeaves) {
    }

    public record LeaveRequest(Long id, LeaveType leaveType, LocalDate startDate, LocalDate endDate,
                               int chargeableDays, LeaveStatus status, LocalDate appliedAt) {
    }

    public record Holiday(Long id, String name, LocalDate date, HolidayType type) {
    }

    public record RegularizationPanel(long pendingCount, List<RegularizationRequest> recentPendingRequests) {
    }

    public record RegularizationRequest(Long id, LocalDate attendanceDate, RegularizationType type,
                                        LocalDateTime submittedAt) {
    }

    public record PayrollSummary(Long id, int year, int month, String currency, BigDecimal grossEarnings,
                                 BigDecimal netPayable, PayrollRes.PaymentStatus paymentStatus,
                                 LocalDateTime finalizedAt) {
    }
}
