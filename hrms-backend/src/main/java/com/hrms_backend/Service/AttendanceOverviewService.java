package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceOverviewRes;
import com.hrms_backend.Entity.AttendanceDayType;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.LeaveRepo;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class AttendanceOverviewService {

    private static final Set<AttendenceStatus> PRESENT_STATUSES = EnumSet.of(
            AttendenceStatus.PRESENT, AttendenceStatus.LATE, AttendenceStatus.HALF_DAY,
            AttendenceStatus.IN_PROGRESS, AttendenceStatus.MISSING_CHECK_OUT);

    private final AttendenceRepo attendanceRepo;
    private final EmployeeRepo employeeRepo;
    private final LeaveRepo leaveRepo;
    private final AttendanceDayResolverService dayResolver;

    public AttendanceOverviewService(AttendenceRepo attendanceRepo, EmployeeRepo employeeRepo, LeaveRepo leaveRepo,
                                     AttendanceDayResolverService dayResolver) {
        this.attendanceRepo = attendanceRepo;
        this.employeeRepo = employeeRepo;
        this.leaveRepo = leaveRepo;
        this.dayResolver = dayResolver;
    }

    AttendanceOverviewRes organizationToday(LocalDate date) {
        long eligible = employeeRepo.countAttendanceEligible(date, null);
        return summarize(date, null, dayResolver.resolveCalendarDay(date), eligible);
    }

    AttendanceOverviewRes teamToday(Long managerId, LocalDate date, AttendanceDayResolverService.CalendarDay calendar) {
        Objects.requireNonNull(managerId, "Manager ID is required for team attendance");
        long eligible = employeeRepo.countAttendanceEligible(date, managerId);
        return summarize(date, managerId, calendar, eligible);
    }

    private AttendanceOverviewRes summarize(LocalDate date, Long managerId, AttendanceDayResolverService.CalendarDay calendar,
                                            long eligible) {
        Map<AttendenceStatus, Long> statusCounts = new EnumMap<>(AttendenceStatus.class);
        long recorded = 0;
        long late = 0;
        long checkedIn = 0;
        for (var row : attendanceRepo.countActiveTodayAttendance(date, managerId)) {
            statusCounts.put(row.getStatus(), row.getTotal());
            recorded += row.getTotal();
            late += row.getStatus() == AttendenceStatus.LATE ? row.getTotal() : row.getLateArrivals();
            if (row.getStatus() == AttendenceStatus.IN_PROGRESS) {
                checkedIn = row.getOpenCheckIns();
            }
        }
        long unrecordedLeave = calendar.leaveChargeable()
                ? leaveRepo.countActiveEmployeesOnLeaveWithoutAttendance(LeaveStatus.APPROVED, date, managerId) : 0;
        long present = PRESENT_STATUSES.stream().mapToLong(status -> statusCounts.getOrDefault(status, 0L)).sum();
        long notMarked = calendar.dayType() == AttendanceDayType.WORKING_DAY
                ? eligible - recorded - unrecordedLeave : 0;

        return new AttendanceOverviewRes(calendar.dayType(), calendar.policy() != null, eligible, present,
                statusCounts.getOrDefault(AttendenceStatus.ABSENT, 0L), late,
                statusCounts.getOrDefault(AttendenceStatus.ON_LEAVE, 0L) + unrecordedLeave, checkedIn,
                statusCounts.getOrDefault(AttendenceStatus.MISSING_CHECK_OUT, 0L), notMarked);
    }
}
