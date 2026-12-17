package com.hrms_backend.Service;

import com.hrms_backend.DTO.HRDashboardRes;
import com.hrms_backend.DTO.HRDashboardRes.*;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.EmployeeDocument;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.PayrollStatus;
import com.hrms_backend.Entity.RegularizationStatus;
import com.hrms_backend.Repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class HRDashboardService {

    private static final PageRequest PREVIEW = PageRequest.of(0, 5);
    private static final PageRequest ACTIVITY_PREVIEW = PageRequest.of(0, 8);

    private final EmployeeRepo employeeRepo;
    private final DepartmentRepo departmentRepo;
    private final AttendenceRepo attendanceRepo;
    private final AttendanceOverviewService attendanceOverview;
    private final LeaveRepo leaveRepo;
    private final UserRepository userRepo;
    private final AttendanceRegularizationRepo regularizationRepo;
    private final ProfileChangeRequestRepo profileRequestRepo;
    private final EmployeeDocumentRepo documentRepo;
    private final HolidayService holidayService;
    private final PayrollRepo payrollRepo;

    public HRDashboardService(EmployeeRepo employeeRepo, DepartmentRepo departmentRepo, AttendenceRepo attendanceRepo,
                              AttendanceOverviewService attendanceOverview, LeaveRepo leaveRepo, UserRepository userRepo,
                              AttendanceRegularizationRepo regularizationRepo, ProfileChangeRequestRepo profileRequestRepo,
                              EmployeeDocumentRepo documentRepo, HolidayService holidayService, PayrollRepo payrollRepo) {
        this.employeeRepo = employeeRepo;
        this.departmentRepo = departmentRepo;
        this.attendanceRepo = attendanceRepo;
        this.attendanceOverview = attendanceOverview;
        this.leaveRepo = leaveRepo;
        this.userRepo = userRepo;
        this.regularizationRepo = regularizationRepo;
        this.profileRequestRepo = profileRequestRepo;
        this.documentRepo = documentRepo;
        this.holidayService = holidayService;
        this.payrollRepo = payrollRepo;
    }

    public HRDashboardRes getDashboard(LocalDateTime asOf) {
        LocalDate today = asOf.toLocalDate();
        YearMonth month = YearMonth.from(today);
        List<MonthlyJoining> joiningTrend = joiningTrend(month);
        Map<LeaveStatus, Long> leaveDistribution = zeroCounts(LeaveStatus.class);
        leaveRepo.countByStatus().forEach(row -> leaveDistribution.put(row.getStatus(), row.getTotal()));
        long joiningThisMonth = joiningTrend.getLast().employeeCount();

        return new HRDashboardRes(today, employeeStatistics(today, joiningThisMonth), attendanceOverview.organizationToday(today),
                pendingActions(leaveDistribution.get(LeaveStatus.PENDING)),
                charts(today, month, leaveDistribution, joiningTrend), upcomingHolidays(today),
                recentActivities(asOf), payrollSummary(month));
    }

    private EmployeeStatistics employeeStatistics(LocalDate today, long joiningThisMonth) {
        List<DepartmentCount> distribution = departmentRepo.countEmployeesByDepartment().stream()
                .map(department -> new DepartmentCount(department.getDepartmentId(), department.getDepartmentName(),
                        department.getTotal()))
                .toList();
        long total = distribution.stream().mapToLong(DepartmentCount::employeeCount).sum();
        long active = employeeRepo.countByUser_EnabledTrue();
        List<RecentJoiner> recentlyJoined = employeeRepo.findRecentJoiners(today.minusDays(29), today, PREVIEW).stream()
                .map(employee -> new RecentJoiner(employee.getEmployeeId(), employee.getEmployeeCode(),
                        employee.getEmployeeName(), employee.getDepartmentName(), employee.getDesignation(),
                        employee.getJoinDate()))
                .toList();
        return new EmployeeStatistics(total, active, total - active, distribution.size(), distribution, recentlyJoined,
                joiningThisMonth);
    }

    private PendingActions pendingActions(long pendingLeave) {
        return new PendingActions(userRepo.countByApprovalStatus(ApprovalStatus.PENDING), pendingLeave,
                regularizationRepo.countByRegularizationStatus(RegularizationStatus.PENDING),
                profileRequestRepo.countByStatus(ApprovalStatus.PENDING),
                documentRepo.countByStatus(EmployeeDocument.Status.PENDING));
    }

    private Charts charts(LocalDate today, YearMonth month, Map<LeaveStatus, Long> leaveDistribution,
                          List<MonthlyJoining> joiningTrend) {
        LocalDate weekStart = today.minusDays(6);
        LocalDate monthStart = month.atDay(1);
        LocalDate firstDate = weekStart.isBefore(monthStart) ? weekStart : monthStart;
        Map<LocalDate, Map<AttendenceStatus, Long>> week = new HashMap<>();
        Map<AttendenceStatus, Long> monthly = zeroCounts(AttendenceStatus.class);
        for (var row : attendanceRepo.countStatusesByDate(firstDate, today)) {
            if (!row.getAttendanceDate().isBefore(monthStart)) {
                monthly.merge(row.getStatus(), row.getTotal(), Long::sum);
            }
            if (!row.getAttendanceDate().isBefore(weekStart)) {
                week.computeIfAbsent(row.getAttendanceDate(), date -> zeroCounts(AttendenceStatus.class))
                        .put(row.getStatus(), row.getTotal());
            }
        }
        List<DailyAttendance> lastSevenDays = weekStart.datesUntil(today.plusDays(1)).map(date -> {
            Map<AttendenceStatus, Long> counts = week.get(date);
            if (counts == null) {
                counts = zeroCounts(AttendenceStatus.class);
            }
            return new DailyAttendance(date, total(counts), counts);
        }).toList();
        return new Charts(lastSevenDays, new MonthlyAttendance(month, total(monthly), monthly),
                leaveDistribution, joiningTrend);
    }

    private List<MonthlyJoining> joiningTrend(YearMonth month) {
        YearMonth start = month.minusMonths(5);
        Map<YearMonth, Long> counts = new HashMap<>();
        for (var row : employeeRepo.countJoinsByMonth(start.atDay(1), month.atEndOfMonth())) {
            counts.put(YearMonth.of(row.getJoinYear(), row.getJoinMonth()), row.getTotal());
        }
        return IntStream.range(0, 6).mapToObj(start::plusMonths)
                .map(period -> new MonthlyJoining(period, counts.getOrDefault(period, 0L)))
                .toList();
    }

    private List<UpcomingHoliday> upcomingHolidays(LocalDate today) {
        return holidayService.getUpcomingHolidays(today, PageRequest.of(0, 5, Sort.by("holidayDate")))
                .map(holiday -> new UpcomingHoliday(holiday.getId(), holiday.getName(), holiday.getHolidayDate(),
                        holiday.getHolidayType()))
                .getContent();
    }

    private List<EmployeeActivity> recentActivities(LocalDateTime asOf) {
        return Stream.of(
                        activities(employeeRepo.findRecentProfileCreations(asOf, ACTIVITY_PREVIEW),
                                ActivityType.EMPLOYEE_PROFILE_CREATED),
                        activities(attendanceRepo.findRecentCheckIns(asOf, ACTIVITY_PREVIEW), ActivityType.CHECK_IN),
                        activities(attendanceRepo.findRecentCheckOuts(asOf, ACTIVITY_PREVIEW), ActivityType.CHECK_OUT))
                .flatMap(stream -> stream)
                .sorted(Comparator.comparing(EmployeeActivity::occurredAt)
                        .thenComparing(EmployeeActivity::type)
                        .thenComparing(EmployeeActivity::referenceId).reversed())
                .limit(ACTIVITY_PREVIEW.getPageSize())
                .toList();
    }

    private Stream<EmployeeActivity> activities(List<EmployeeActivityRow> rows, ActivityType type) {
        return rows.stream().map(row -> new EmployeeActivity(type, row.getReferenceId(), row.getEmployeeId(),
                row.getEmployeeName(), row.getOccurredAt()));
    }

    private PayrollSummary payrollSummary(YearMonth month) {
        Map<PayrollStatus, Long> counts = zeroCounts(PayrollStatus.class);
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        long simulated = 0;
        for (var row : payrollRepo.summarizeMonth(month.atDay(1))) {
            counts.put(row.getStatus(), row.getTotal());
            if (row.getStatus() == PayrollStatus.FINALIZED) {
                gross = row.getGrossEarnings();
                net = row.getNetPayable();
                simulated = row.getSimulatedCount();
            }
        }
        return new PayrollSummary(month, PayrollService.CURRENCY, total(counts), counts, simulated,
                counts.get(PayrollStatus.FINALIZED) - simulated, gross, net);
    }

    private <E extends Enum<E>> Map<E, Long> zeroCounts(Class<E> statusType) {
        Map<E, Long> counts = new EnumMap<>(statusType);
        for (E status : statusType.getEnumConstants()) {
            counts.put(status, 0L);
        }
        return counts;
    }

    private long total(Map<?, Long> counts) {
        return counts.values().stream().mapToLong(Long::longValue).sum();
    }
}
