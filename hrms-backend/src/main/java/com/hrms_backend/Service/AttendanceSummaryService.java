package com.hrms_backend.Service;

import com.hrms_backend.DTO.MonthlyAttendanceSummaryRes;

import com.hrms_backend.Entity.*;

import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AttendanceSummaryService {

    private final AttendenceRepo attendenceRepo;

    private final EmployeeRepo employeeRepo;

    public AttendanceSummaryService(
            AttendenceRepo attendenceRepo,
            EmployeeRepo employeeRepo
    ) {

        this.attendenceRepo = attendenceRepo;

        this.employeeRepo = employeeRepo;
    }

    // Employee's own summary

    public MonthlyAttendanceSummaryRes getMySummary(
            String email,
            Integer year,
            Integer month
    ) {

        Employee employee = employeeRepo
                .findByUser_Email(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee profile not found"
                        ));

        return generateSummary(
                employee,
                year,
                month
        );
    }

    // HR/Admin employee summary

    public MonthlyAttendanceSummaryRes getEmployeeSummary(
            Long employeeId,
            Integer year,
            Integer month
    ) {

        Employee employee = employeeRepo
                .findById(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee not found"
                        ));

        return generateSummary(
                employee,
                year,
                month
        );
    }

    private MonthlyAttendanceSummaryRes generateSummary(
            Employee employee,
            Integer year,
            Integer month
    ) {

        validateMonth(year, month);

        YearMonth yearMonth =
                YearMonth.of(year, month);

        List<Attendance> records =
                attendenceRepo
                        .findByEmployee_IdAndAttendanceDateBetween(
                                employee.getId(),
                                yearMonth.atDay(1),
                                yearMonth.atEndOfMonth()
                        );

        long present = 0;
        long late = 0;
        long halfDay = 0;
        long absent = 0;
        long leave = 0;
        long paidLeave = 0;
        long unpaidLeave = 0;
        long holiday = 0;
        long weeklyOff = 0;
        long missingCheckOut = 0;
        long inProgress = 0;

        long holidayWorked = 0;
        long weeklyOffWorked = 0;

        long workingMinutes = 0;
        long overtimeMinutes = 0;
        long lateMinutes = 0;
        long earlyDepartureMinutes = 0;

        for (Attendance attendance : records) {

            switch (attendance.getStatus()) {

                case PRESENT -> present++;

                case LATE -> late++;

                case HALF_DAY -> halfDay++;

                case ABSENT -> absent++;

                case HOLIDAY -> holiday++;

                case WEEKLY_OFF -> weeklyOff++;

                case MISSING_CHECK_OUT ->
                        missingCheckOut++;

                case IN_PROGRESS -> inProgress++;

                case ON_LEAVE -> {

                    leave++;

                    if (attendance.getLeave() != null) {

                        if (attendance.getLeave()
                                .getLeaveType()
                                == LeaveType.UNPAID) {

                            unpaidLeave++;

                        } else {

                            paidLeave++;
                        }
                    }
                }
            }

            boolean worked =
                    attendance.getCheckIn() != null
                            && attendance.getCheckOut() != null
                            && safeValue(
                            attendance.getWorkingMinutes()
                    ) > 0;

            if (worked) {

                if (attendance.getDayType()
                        == AttendanceDayType.HOLIDAY) {

                    holidayWorked++;
                }

                if (attendance.getDayType()
                        == AttendanceDayType.WEEKLY_OFF) {

                    weeklyOffWorked++;
                }
            }

            workingMinutes += safeValue(
                    attendance.getWorkingMinutes()
            );

            overtimeMinutes += safeValue(
                    attendance.getOvertimeMinutes()
            );

            lateMinutes += safeValue(
                    attendance.getLateMinutes()
            );

            earlyDepartureMinutes += safeValue(
                    attendance.getEarlyDepartureMinutes()
            );
        }

        BigDecimal attendanceEquivalentDays =
                BigDecimal.valueOf(present + late)
                        .add(
                                BigDecimal.valueOf(halfDay)
                                        .multiply(
                                                new BigDecimal("0.5")
                                        )
                        );

        MonthlyAttendanceSummaryRes response =
                new MonthlyAttendanceSummaryRes();

        response.setEmployeeId(employee.getId());

        response.setEmployeeName(
                employee.getUser().getName()
        );

        response.setYear(year);
        response.setMonth(month);

        response.setTotalAttendanceRecords(
                (long) records.size()
        );

        response.setPresentDays(present);
        response.setLateDays(late);
        response.setHalfDays(halfDay);
        response.setAbsentDays(absent);
        response.setLeaveDays(leave);
        response.setPaidLeaveDays(paidLeave);
        response.setUnpaidLeaveDays(unpaidLeave);
        response.setHolidays(holiday);
        response.setWeeklyOffs(weeklyOff);

        response.setHolidayWorkedDays(
                holidayWorked
        );

        response.setWeeklyOffWorkedDays(
                weeklyOffWorked
        );

        response.setMissingCheckOutDays(
                missingCheckOut
        );

        response.setInProgressDays(inProgress);

        response.setTotalWorkingMinutes(
                workingMinutes
        );

        response.setTotalOvertimeMinutes(
                overtimeMinutes
        );

        response.setTotalLateMinutes(
                lateMinutes
        );

        response.setTotalEarlyDepartureMinutes(
                earlyDepartureMinutes
        );

        response.setAttendanceEquivalentDays(
                attendanceEquivalentDays
        );

        return response;
    }

    private long safeValue(Long value) {

        return value == null
                ? 0L
                : value;
    }

    private void validateMonth(
            Integer year,
            Integer month
    ) {

        if (year == null
                || year < 2000
                || year > 9999) {

            throw new BadRequestException(
                    "Invalid year"
            );
        }

        if (month == null
                || month < 1
                || month > 12) {

            throw new BadRequestException(
                    "Month must be between 1 and 12"
            );
        }
    }
}