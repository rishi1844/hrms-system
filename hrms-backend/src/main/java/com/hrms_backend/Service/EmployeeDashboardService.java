package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeDashboardRes;
import com.hrms_backend.DTO.EmployeeDashboardRes.*;
import com.hrms_backend.DTO.EmployeeProfileDto;
import com.hrms_backend.DTO.LeaveRes;
import com.hrms_backend.DTO.MonthlyAttendanceSummaryRes;
import com.hrms_backend.Entity.WorkPolicy;
import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.WorkPolicyRepo;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class EmployeeDashboardService {

    private static final int UPCOMING_DAYS = 30;
    private static final int PREVIEW_SIZE = 5;
    private static final PageRequest RECENT_PENDING_LEAVE = PageRequest.of(0, PREVIEW_SIZE,
            Sort.by(Sort.Direction.DESC, "appliedAt", "id"));

    private final EmployeeProfileService profileService;
    private final AttendenceRepo attendenceRepo;
    private final AttendanceSummaryService attendanceSummaryService;
    private final LeaveManageService leaveManageService;
    private final LeaveService leaveService;
    private final HolidayService holidayService;
    private final WorkPolicyRepo workPolicyRepo;
    private final AttendanceRegularizationService regularizationService;
    private final PayrollService payrollService;
    private final NotificationService notifications;

    public EmployeeDashboardService(EmployeeProfileService profileService, AttendenceRepo attendenceRepo,
                                    AttendanceSummaryService attendanceSummaryService, LeaveManageService leaveManageService,
                                    LeaveService leaveService, HolidayService holidayService, WorkPolicyRepo workPolicyRepo,
                                    AttendanceRegularizationService regularizationService, PayrollService payrollService,
                                    NotificationService notifications) {
        this.profileService = profileService;
        this.attendenceRepo = attendenceRepo;
        this.attendanceSummaryService = attendanceSummaryService;
        this.leaveManageService = leaveManageService;
        this.leaveService = leaveService;
        this.holidayService = holidayService;
        this.workPolicyRepo = workPolicyRepo;
        this.regularizationService = regularizationService;
        this.payrollService = payrollService;
        this.notifications = notifications;
    }

    public EmployeeDashboardRes getMyDashboard(String email, LocalDate today, String photoUrl) {
        Long employeeId = profileService.ownEmployeeId(email);
        EmployeeProfileDto.Profile profile = profileService.get(employeeId, photoUrl, today);
        Profile employee = new Profile(employeeId, profile.employeeCode(), profile.name(), profile.photoUrl(),
                profile.department(), profile.designation(), profile.reportingManager());

        return new EmployeeDashboardRes(today, employee, profile.assignedShift(),
                todayAttendance(employeeId, today),
                monthlyAttendance(employeeId, today),
                leavePanel(employeeId, today.getYear()),
                upcomingHolidays(today),
                upcomingWeeklyOffs(today),
                regularizationPanel(employeeId),
                latestFinalizedPayroll(email),
                notifications.getInbox(email, false, 0, PREVIEW_SIZE).getContent());
    }

    private TodayAttendance todayAttendance(Long employeeId, LocalDate today) {
        return attendenceRepo.findByEmployee_IdAndAttendanceDate(employeeId, today)
                .map(record -> new TodayAttendance(record.getStatus().name(), record.getDayType(),
                        record.getCheckIn(), record.getCheckOut()))
                .orElseGet(() -> new TodayAttendance("NOT_MARKED", null, null, null));
    }

    private MonthlyAttendance monthlyAttendance(Long employeeId, LocalDate today) {
        MonthlyAttendanceSummaryRes summary = attendanceSummaryService
                .getEmployeeSummary(employeeId, today.getYear(), today.getMonthValue());
        BigDecimal hours = BigDecimal.valueOf(summary.getTotalWorkingMinutes())
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);

        return new MonthlyAttendance(summary.getYear(), summary.getMonth(), summary.getTotalAttendanceRecords(),
                summary.getPresentDays(), summary.getAbsentDays(), summary.getLateDays(), summary.getHalfDays(),
                summary.getLeaveDays(), summary.getTotalWorkingMinutes(), hours);
    }

    private LeavePanel leavePanel(Long employeeId, int year) {
        List<LeaveBalance> balances = leaveManageService.findEmployeeLeaveBalances(employeeId, year).stream()
                .map(balance -> new LeaveBalance(balance.getLeaveType(), balance.getTotalLeaves(),
                        balance.getUsedLeaves(), balance.getPendingLeaves(), balance.getAvailableLeaves()))
                .sorted(Comparator.comparing(LeaveBalance::leaveType))
                .toList();
        List<LeaveRequest> recent = leaveService.getRecentRequests(employeeId).stream()
                .map(this::toLeaveRequest)
                .toList();
        var pending = leaveService.getPendingRequestsForEmployee(employeeId, RECENT_PENDING_LEAVE);
        return new LeavePanel(year, balances, pending.getTotalElements(), recent,
                pending.map(this::toLeaveRequest).getContent());
    }

    private LeaveRequest toLeaveRequest(LeaveRes request) {
        return new LeaveRequest(request.getId(), request.getLeaveType(), request.getStartDate(),
                request.getEndDate(), request.getChargeableDays(), request.getStatus(), request.getAppliedAt());
    }

    private List<Holiday> upcomingHolidays(LocalDate today) {
        return holidayService.getUpcomingHolidays(today, PageRequest.of(0, PREVIEW_SIZE, Sort.by("holidayDate")))
                .map(holiday -> new Holiday(holiday.getId(), holiday.getName(), holiday.getHolidayDate(),
                        holiday.getHolidayType()))
                .getContent();
    }

    private List<LocalDate> upcomingWeeklyOffs(LocalDate today) {
        LocalDate endExclusive = today.plusDays(UPCOMING_DAYS);
        Map<Integer, Set<DayOfWeek>> weeklyOffsByYear = workPolicyRepo
                .findByLeaveYearBetween(today.getYear(), endExclusive.minusDays(1).getYear()).stream()
                .collect(Collectors.toMap(WorkPolicy::getLeaveYear, WorkPolicy::getWeeklyOffDays));

        return today.datesUntil(endExclusive)
                .filter(date -> weeklyOffsByYear.getOrDefault(date.getYear(), Set.of()).contains(date.getDayOfWeek()))
                .toList();
    }

    private RegularizationPanel regularizationPanel(Long employeeId) {
        var pending = regularizationService.getPendingRequestsForEmployee(employeeId,
                PageRequest.of(0, PREVIEW_SIZE, Sort.by(Sort.Direction.DESC, "createdDate", "id")));
        List<RegularizationRequest> recent = pending.map(request -> new RegularizationRequest(request.getId(),
                request.getAttendanceDate(), request.getRegularizationType(), request.getCreatedDate())).getContent();
        return new RegularizationPanel(pending.getTotalElements(), recent);
    }

    private PayrollSummary latestFinalizedPayroll(String email) {
        return payrollService.getMine(email, 0, 1).stream()
                .map(payroll -> new PayrollSummary(payroll.id(), payroll.year(), payroll.month(),
                        payroll.amounts().currency(), payroll.amounts().grossEarnings(), payroll.amounts().netPayable(),
                        payroll.paymentStatus(), payroll.finalizedAt()))
                .findFirst()
                .orElse(null);
    }
}
