package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.PayrollStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

public record HRDashboardRes(
        LocalDate date,
        EmployeeStatistics employees,
        AttendanceOverviewRes todayAttendance,
        PendingActions pendingActions,
        Charts charts,
        List<UpcomingHoliday> upcomingHolidays,
        List<EmployeeActivity> recentEmployeeActivities,
        PayrollSummary currentMonthPayroll
) {
    public record EmployeeStatistics(long totalEmployees, long activeEmployees, long inactiveEmployees,
                                     int totalDepartments, List<DepartmentCount> departmentDistribution,
                                     List<RecentJoiner> recentlyJoined, long joiningThisMonth) {
    }

    public record DepartmentCount(Long departmentId, String departmentName, long employeeCount) {
    }

    public record RecentJoiner(Long employeeId, String employeeCode, String name, String department,
                               String designation, LocalDate joinDate) {
    }

    public record PendingActions(long userApprovals, long leaveApplications, long attendanceRegularizations,
                                 long profileChanges, long documentVerifications) {
    }

    public record Charts(List<DailyAttendance> lastSevenDays, MonthlyAttendance monthlyAttendance,
                         Map<LeaveStatus, Long> leaveStatusDistribution, List<MonthlyJoining> joiningTrend) {
    }

    public record DailyAttendance(LocalDate date, long totalRecords, Map<AttendenceStatus, Long> statusCounts) {
    }

    public record MonthlyAttendance(YearMonth month, long totalRecords, Map<AttendenceStatus, Long> statusCounts) {
    }

    public record MonthlyJoining(YearMonth month, long employeeCount) {
    }

    public record UpcomingHoliday(Long id, String name, LocalDate date, HolidayType type) {
    }

    public enum ActivityType { EMPLOYEE_PROFILE_CREATED, CHECK_IN, CHECK_OUT }

    public record EmployeeActivity(ActivityType type, Long referenceId, Long employeeId, String employeeName,
                                   LocalDateTime occurredAt) {
    }

    public record PayrollSummary(YearMonth month, String currency, long totalRecords, Map<PayrollStatus, Long> statusCounts,
                                 long simulatedPaid, long finalizedUnpaid,
                                 BigDecimal finalizedGrossEarnings, BigDecimal finalizedNetPayable) {
    }
}
