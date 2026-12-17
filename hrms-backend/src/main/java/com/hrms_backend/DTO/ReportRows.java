package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendanceDayType;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Entity.PayrollStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ReportRows {

    private ReportRows() {
    }

    public interface Row {
        Object[] csvValues();
    }

    public record EmployeeRow(Long id, String employeeCode, String employeeName, Long departmentId,
                              String departmentName, String designation, LocalDate joinDate,
                              LocalDate lastWorkingDate, Boolean enabled) implements Row {
        @Override
        public Object[] csvValues() {
            return new Object[]{id, employeeCode, employeeName, departmentId, departmentName, designation,
                    joinDate, lastWorkingDate, enabled};
        }
    }

    public record DepartmentRow(Long id, String name, Boolean enabled,
                                long totalEmployees, long enabledEmployees) implements Row {
        @Override
        public Object[] csvValues() {
            return new Object[]{id, name, enabled, totalEmployees, enabledEmployees};
        }
    }

    public record AttendanceRow(Long id, Long employeeId, String employeeCode, String employeeName,
                                Long departmentId, String departmentName, LocalDate date,
                                AttendenceStatus status, AttendanceDayType dayType, LocalDateTime checkIn,
                                LocalDateTime checkOut, boolean lateArrival, Long lateMinutes,
                                Long workingMinutes) implements Row {
        @Override
        public Object[] csvValues() {
            return new Object[]{id, employeeId, employeeCode, employeeName, departmentId, departmentName, date,
                    status, dayType, checkIn, checkOut, lateArrival, lateMinutes, workingMinutes};
        }
    }

    public record MonthlyAttendanceRow(Long employeeId, String employeeCode, String employeeName,
                                       Long departmentId, String departmentName, int year, int month,
                                       long totalRecords, long presentDays, long lateDays, long halfDays,
                                       long absentDays, long leaveDays, long holidayDays, long weeklyOffDays,
                                       long inProgressDays, long missingCheckoutDays, long lateArrivals,
                                       long workingMinutes) implements Row {
        @Override
        public Object[] csvValues() {
            return new Object[]{employeeId, employeeCode, employeeName, departmentId, departmentName, year, month,
                    totalRecords, presentDays, lateDays, halfDays, absentDays, leaveDays, holidayDays, weeklyOffDays,
                    inProgressDays, missingCheckoutDays, lateArrivals, workingMinutes};
        }
    }

    public record LeaveBalanceRow(Long id, Long employeeId, String employeeCode, String employeeName,
                                  Long departmentId, String departmentName, int year, LeaveType leaveType,
                                  int totalLeaves, int usedLeaves, int pendingLeaves) implements Row {
        public int getAvailableLeaves() {
            return totalLeaves - usedLeaves - pendingLeaves;
        }

        @Override
        public Object[] csvValues() {
            return new Object[]{id, employeeId, employeeCode, employeeName, departmentId, departmentName, year,
                    leaveType, totalLeaves, usedLeaves, pendingLeaves, getAvailableLeaves()};
        }
    }

    public record LeaveHistoryRow(Long id, Long employeeId, String employeeCode, String employeeName,
                                  Long departmentId, String departmentName, LeaveType leaveType,
                                  LeaveStatus status, LocalDate startDate, LocalDate endDate, Integer chargeableDays,
                                  LocalDate appliedAt) implements Row {
        @Override
        public Object[] csvValues() {
            return new Object[]{id, employeeId, employeeCode, employeeName, departmentId, departmentName,
                    leaveType, status, startDate, endDate, chargeableDays, appliedAt};
        }
    }

    public record PayrollRow(Long id, Long employeeId, String employeeCode, String employeeName,
                             Long departmentId, String departmentName, LocalDate periodStart, String currency,
                             BigDecimal baseSalary, BigDecimal additionalEarnings, BigDecimal deductions,
                             BigDecimal grossEarnings, BigDecimal netPayable, PayrollStatus status,
                             LocalDateTime finalizedAt, LocalDateTime simulatedAt) implements Row {
        public PayrollRes.PaymentStatus getPaymentStatus() {
            return simulatedAt == null ? PayrollRes.PaymentStatus.UNPAID : PayrollRes.PaymentStatus.SIMULATED_PAID;
        }

        @Override
        public Object[] csvValues() {
            return new Object[]{id, employeeId, employeeCode, employeeName, departmentId, departmentName,
                    periodStart, currency, baseSalary, additionalEarnings, deductions, grossEarnings, netPayable,
                    status, getPaymentStatus(), finalizedAt, simulatedAt};
        }
    }
}
