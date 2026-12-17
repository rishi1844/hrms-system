package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeDirectoryRes;
import com.hrms_backend.DTO.ManagerDashboardRes;
import com.hrms_backend.DTO.ManagerDashboardRes.AttendanceRecord;
import com.hrms_backend.DTO.ManagerDashboardRes.LeaveRecord;
import com.hrms_backend.DTO.ManagerDashboardRes.Team;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.LeaveRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ManagerDashboardService {

    private static final Pageable PREVIEW = PageRequest.of(0, 5);
    private static final int UPCOMING_LEAVE_DAYS = 30;
    private static final int MAX_HISTORY_DAYS = 366;

    private final EmployeeRepo employeeRepo;
    private final AttendenceRepo attendanceRepo;
    private final LeaveRepo leaveRepo;
    private final AttendanceDayResolverService dayResolver;
    private final AttendanceOverviewService attendanceOverview;

    public ManagerDashboardService(EmployeeRepo employeeRepo, AttendenceRepo attendanceRepo, LeaveRepo leaveRepo,
                                   AttendanceDayResolverService dayResolver, AttendanceOverviewService attendanceOverview) {
        this.employeeRepo = employeeRepo;
        this.attendanceRepo = attendanceRepo;
        this.leaveRepo = leaveRepo;
        this.dayResolver = dayResolver;
        this.attendanceOverview = attendanceOverview;
    }

    public ManagerDashboardRes getDashboard(String email, LocalDate today) {
        Long managerId = findManagerId(email);
        Page<EmployeeDirectoryRes> members = employeeRepo.findManagerDirectory(managerId, PREVIEW);
        long active = employeeRepo.countByManager_IdAndUser_EnabledTrue(managerId);
        var calendar = dayResolver.resolveCalendarDay(today);
        return new ManagerDashboardRes(today,
                new Team(members.getTotalElements(), active, members.getTotalElements() - active, members.getContent()),
                attendanceOverview.teamToday(managerId, today, calendar),
                onLeaveToday(managerId, today, calendar.leaveChargeable(), PREVIEW).getContent(),
                upcomingLeaves(managerId, null, today, PREVIEW).getContent());
    }

    public Page<EmployeeDirectoryRes> getTeam(String email, int page, int size) {
        return employeeRepo.findManagerDirectory(findManagerId(email), pageRequest(page, size));
    }

    public Page<AttendanceRecord> getAttendance(String email, LocalDate today, Long employeeId, AttendenceStatus status,
                                                LocalDate from, LocalDate to, int page, int size) {
        Long managerId = findManagerId(email);
        validateTeamMember(managerId, employeeId);
        DateRange dates = historyRange(from, to, today, 1);
        if (dates.end().isAfter(today)) {
            throw new BadRequestException("Attendance history cannot include future dates");
        }
        return attendanceRepo.findTeamAttendance(managerId, employeeId, status, dates.start(), dates.end(),
                pageRequest(page, size)).map(row -> new AttendanceRecord(row.getAttendanceId(), row.getEmployeeId(),
                        row.getEmployeeName(), row.getAttendanceDate(), row.getStatus(), row.getCheckIn(),
                        row.getCheckOut(), row.getWorkingMinutes()));
    }

    public Page<LeaveRecord> getLeaveHistory(String email, LocalDate today, Long employeeId, LeaveStatus status,
                                             LocalDate from, LocalDate to, int page, int size) {
        Long managerId = findManagerId(email);
        validateTeamMember(managerId, employeeId);
        DateRange dates = historyRange(from, to, today, 30);
        return leaveRepo.findTeamLeaveHistory(managerId, employeeId, status, dates.start(), dates.end(),
                pageRequest(page, size)).map(this::toLeaveRecord);
    }

    public Page<EmployeeDirectoryRes> getEmployeesOnLeave(String email, LocalDate today, int page, int size) {
        Long managerId = findManagerId(email);
        var calendar = dayResolver.resolveCalendarDay(today);
        return onLeaveToday(managerId, today, calendar.leaveChargeable(), pageRequest(page, size));
    }

    public Page<LeaveRecord> getUpcomingLeaves(String email, LocalDate today, Long employeeId, int page, int size) {
        Long managerId = findManagerId(email);
        validateTeamMember(managerId, employeeId);
        return upcomingLeaves(managerId, employeeId, today, pageRequest(page, size));
    }

    private Page<EmployeeDirectoryRes> onLeaveToday(Long managerId, LocalDate today, boolean chargeable,
                                                    Pageable pageable) {
        return employeeRepo.findManagerEmployeesOnLeave(managerId, today, chargeable, AttendenceStatus.ON_LEAVE,
                LeaveStatus.APPROVED, pageable);
    }

    private Page<LeaveRecord> upcomingLeaves(Long managerId, Long employeeId, LocalDate today, Pageable pageable) {
        return leaveRepo.findUpcomingTeamLeaves(managerId, employeeId, LeaveStatus.APPROVED, today.plusDays(1),
                today.plusDays(UPCOMING_LEAVE_DAYS), pageable).map(this::toLeaveRecord);
    }

    private LeaveRecord toLeaveRecord(LeaveRepo.TeamLeaveRow row) {
        return new LeaveRecord(row.getLeaveId(), row.getEmployeeId(), row.getEmployeeName(), row.getStartDate(),
                row.getEndDate(), row.getStatus());
    }

    private Long findManagerId(String email) {
        return employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Manager employee profile not found"));
    }

    private void validateTeamMember(Long managerId, Long employeeId) {
        if (employeeId != null && !employeeRepo.existsByIdAndManager_Id(employeeId, managerId)) {
            throw new ResourceNotFoundException("Team member not found");
        }
    }

    private PageRequest pageRequest(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size);
    }

    private DateRange historyRange(LocalDate from, LocalDate to, LocalDate today, int defaultDays) {
        LocalDate end = to == null ? today : to;
        if (end.getYear() < 1000 || end.getYear() > 9999) {
            throw new BadRequestException("End date must be between years 1000 and 9999");
        }
        LocalDate start = from == null ? end.minusDays(defaultDays - 1L) : from;
        if (start.getYear() < 1000 || start.isAfter(end) || ChronoUnit.DAYS.between(start, end) >= MAX_HISTORY_DAYS) {
            throw new BadRequestException("Use an ordered date range of at most 366 days in years 1000 to 9999");
        }
        return new DateRange(start, end);
    }

    private record DateRange(LocalDate start, LocalDate end) {
    }
}
