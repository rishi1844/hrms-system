package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceDayContext;

import com.hrms_backend.Entity.*;

import com.hrms_backend.Repository.EmployeeShiftRepo;
import com.hrms_backend.Repository.HolidayRepo;
import com.hrms_backend.Repository.LeaveRepo;
import com.hrms_backend.Repository.WorkPolicyRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class AttendanceDayResolverService {

    private final EmployeeShiftRepo employeeShiftRepo;

    private final HolidayRepo holidayRepo;

    private final LeaveRepo leaveRepo;

    private final WorkPolicyRepo workPolicyRepo;

    public AttendanceDayResolverService(
            EmployeeShiftRepo employeeShiftRepo,
            HolidayRepo holidayRepo,
            LeaveRepo leaveRepo,
            WorkPolicyRepo workPolicyRepo
    ) {

        this.employeeShiftRepo = employeeShiftRepo;
        this.holidayRepo = holidayRepo;
        this.leaveRepo = leaveRepo;
        this.workPolicyRepo = workPolicyRepo;
    }

    public AttendanceDayContext resolveDay(
            Long employeeId,
            LocalDate date
    ) {

        if (employeeId == null || date == null) {

            throw new BadRequestException(
                    "Employee ID and attendance date are required"
            );
        }

        // 1. Find employee's effective shift

        EmployeeShift employeeShift = employeeShiftRepo
                .findEffectiveShift(employeeId, date)
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "No shift assigned for date: " + date
                        ));

        // 2. Find yearly work policy

        WorkPolicy workPolicy = workPolicyRepo
                .findByLeaveYear(date.getYear())
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "Work policy not configured for year: "
                                        + date.getYear()
                        ));

        CalendarDay calendar = resolveCalendarDay(date, workPolicy);

        Leave approvedLeave = leaveRepo
                .findEmployeeLeaveForDate(
                        employeeId,
                        LeaveStatus.APPROVED,
                        date
                )
                .orElse(null);

        AttendanceDayContext context = new AttendanceDayContext();
        context.setEmployeeShift(employeeShift);
        context.setDayType(calendar.dayType());
        context.setHoliday(calendar.holiday());
        context.setWeeklyOff(calendar.weeklyOff());
        context.setApprovedLeave(approvedLeave);
        context.setChargeableLeaveDay(approvedLeave != null && calendar.leaveChargeable());

        return context;
    }

    CalendarDay resolveCalendarDay(LocalDate date) {
        return resolveCalendarDay(date, workPolicyRepo.findByLeaveYear(date.getYear()).orElse(null));
    }

    private CalendarDay resolveCalendarDay(LocalDate date, WorkPolicy policy) {
        Holiday holiday = holidayRepo.findByHolidayDate(date)
                .filter(item -> item.getType() != HolidayType.OPTIONAL)
                .orElse(null);
        boolean weeklyOff = policy != null && policy.getWeeklyOffDays().contains(date.getDayOfWeek());
        return new CalendarDay(holiday, weeklyOff, policy);
    }

    record CalendarDay(Holiday holiday, boolean weeklyOff, WorkPolicy policy) {
        AttendanceDayType dayType() {
            if (holiday != null) {
                return AttendanceDayType.HOLIDAY;
            }
            return weeklyOff ? AttendanceDayType.WEEKLY_OFF : AttendanceDayType.WORKING_DAY;
        }

        boolean leaveChargeable() {
            return policy != null
                    && !(holiday != null && Boolean.TRUE.equals(policy.getExcludeHolidays()))
                    && !(weeklyOff && Boolean.TRUE.equals(policy.getExcludeWeeklyOffs()));
        }
    }
}
