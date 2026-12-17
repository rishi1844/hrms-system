package com.hrms_backend;

import com.hrms_backend.DTO.AttendanceOverviewRes;
import com.hrms_backend.DTO.HRDashboardRes;
import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.HRDashboardService;
import com.hrms_backend.Service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-hr-dashboard-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional(isolation = Isolation.REPEATABLE_READ)
class HRDashboardIntegrationTests {

    private static final String DASHBOARD = "/hr/dashboard";
    private static final LocalDate TODAY = LocalDate.of(2050, 1, 4);
    private static final LocalDateTime AS_OF = TODAY.atTime(18, 0);
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Autowired private MockMvc mvc;
    @Autowired private HRDashboardService dashboardService;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private EmployeeRepo employees;
    @Autowired private DepartmentRepo departments;
    @Autowired private AttendenceRepo attendance;
    @Autowired private WorkPolicyRepo workPolicies;
    @Autowired private LeaveRepo leaves;
    @Autowired private HolidayRepo holidays;
    @Autowired private AttendanceRegularizationRepo regularizations;
    @Autowired private ProfileChangeRequestRepo profileRequests;
    @Autowired private EmployeeDocumentRepo documents;
    @Autowired private PayrollRepo payroll;

    @Test
    void protectsDashboardAndReturnsZeroCountsForAnEmptyOrganization() throws Exception {
        User employee = saveUser(Role.EMPLOYEE, ApprovalStatus.APPROVED, true);
        User manager = saveUser(Role.MANAGER, ApprovalStatus.APPROVED, true);
        User hr = saveUser(Role.HR, ApprovalStatus.APPROVED, true);
        User admin = saveUser(Role.ADMIN, ApprovalStatus.APPROVED, true);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);

        mvc.perform(get(DASHBOARD)).andExpect(status().isUnauthorized());
        mvc.perform(get(DASHBOARD).header("Authorization", bearer(employee))).andExpect(status().isForbidden());
        mvc.perform(get(DASHBOARD).header("Authorization", bearer(manager))).andExpect(status().isForbidden());
        mvc.perform(get(DASHBOARD).header("Authorization", bearer(hr)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath("$.employees.totalEmployees").value(0))
                .andExpect(jsonPath("$.todayAttendance.absent").value(0))
                .andExpect(jsonPath("$.todayAttendance.workPolicyConfigured").value(false))
                .andExpect(jsonPath("$.charts.lastSevenDays.length()").value(7))
                .andExpect(jsonPath("$.charts.lastSevenDays[0].date").value(today.minusDays(6).toString()))
                .andExpect(jsonPath("$.charts.monthlyAttendance.month").value(YearMonth.from(today).toString()))
                .andExpect(jsonPath("$.charts.monthlyAttendance.statusCounts.ABSENT").value(0))
                .andExpect(jsonPath("$.charts.joiningTrend.length()").value(6))
                .andExpect(jsonPath("$.upcomingHolidays").isEmpty())
                .andExpect(jsonPath("$.recentEmployeeActivities").isEmpty())
                .andExpect(jsonPath("$.currentMonthPayroll.finalizedNetPayable").value(0));
        mvc.perform(get(DASHBOARD).header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pendingActions.userApprovals").value(0));
    }

    @Test
    void aggregatesEmployeesAttendanceApprovalsChartsAndDummyPayroll() {
        Department engineering = saveDepartment("Engineering");
        Department operations = saveDepartment("Operations");
        saveDepartment("Empty department");
        Employee present = saveEmployee("Present", engineering, TODAY.minusDays(1), true);
        Employee late = saveEmployee("Late", engineering, TODAY.minusMonths(1), true);
        Employee halfDay = saveEmployee("Half day", engineering, TODAY.minusMonths(5), true);
        Employee checkedIn = saveEmployee("Checked in", engineering, TODAY.minusYears(1), true);
        Employee missingCheckOut = saveEmployee("Missing check-out", engineering, TODAY.minusYears(1), true);
        Employee absent = saveEmployee("Absent", engineering, TODAY.minusYears(1), true);
        Employee recordedLeave = saveEmployee("Recorded leave", engineering, TODAY.minusDays(25), true);
        Employee approvedLeave = saveEmployee("Approved leave", engineering, TODAY.minusYears(1), true);
        Employee unmarked = saveEmployee("Unmarked", engineering, TODAY.minusYears(1), true);
        Employee inactive = saveEmployee("Inactive", operations, TODAY.minusMonths(1), false);
        saveEmployee("Joining later", operations, TODAY.plusDays(10), true);

        saveWorkPolicy();
        saveHoliday(TODAY.minusDays(1), HolidayType.COMPANY);
        saveHoliday(TODAY, HolidayType.OPTIONAL);
        saveHoliday(TODAY.plusDays(4), HolidayType.FESTIVAL);
        saveAttendance(present, TODAY, AttendenceStatus.PRESENT, 9, 17, false);
        saveAttendance(late, TODAY, AttendenceStatus.LATE, 10, 16, false);
        saveAttendance(halfDay, TODAY, AttendenceStatus.HALF_DAY, 10, 13, true);
        saveAttendance(checkedIn, TODAY, AttendenceStatus.IN_PROGRESS, 9, null, false);
        saveAttendance(missingCheckOut, TODAY, AttendenceStatus.MISSING_CHECK_OUT, 9, null, false);
        saveAttendance(absent, TODAY, AttendenceStatus.ABSENT, 9, 10, false);
        saveAttendance(recordedLeave, TODAY, AttendenceStatus.ON_LEAVE, null, null, false);
        saveAttendance(inactive, TODAY, AttendenceStatus.PRESENT, 9, 16, false);
        saveAttendance(present, TODAY.minusDays(5), AttendenceStatus.PRESENT, 9, 17, false);
        saveAttendance(present, TODAY.minusDays(7), AttendenceStatus.ABSENT, null, null, false);
        saveAttendance(present, TODAY.plusDays(1), AttendenceStatus.PRESENT, null, null, false);

        saveLeave(recordedLeave, TODAY, LeaveStatus.APPROVED);
        saveLeave(approvedLeave, TODAY, LeaveStatus.APPROVED);
        saveLeave(unmarked, TODAY, LeaveStatus.PENDING);
        saveLeave(absent, TODAY.minusDays(3), LeaveStatus.REJECTED);
        saveLeave(absent, TODAY.minusDays(2), LeaveStatus.CANCELLED);
        saveUser(Role.EMPLOYEE, ApprovalStatus.PENDING, true);
        saveRegularization(present, RegularizationStatus.PENDING);
        saveRegularization(present, RegularizationStatus.APPROVED);
        saveProfileRequest(late, ApprovalStatus.PENDING);
        saveProfileRequest(late, ApprovalStatus.REJECTED);
        saveDocument(halfDay, EmployeeDocument.Status.PENDING);
        saveDocument(halfDay, EmployeeDocument.Status.VERIFIED);

        YearMonth month = YearMonth.from(TODAY);
        savePayroll(present, month.minusMonths(1), PayrollStatus.FINALIZED, true, "50000", "49000");
        savePayroll(present, month, PayrollStatus.FINALIZED, true, "1000", "900");
        savePayroll(late, month, PayrollStatus.FINALIZED, false, "1800", "1600");
        savePayroll(halfDay, month, PayrollStatus.CALCULATED, false, "50000", "49000");

        HRDashboardRes dashboard = dashboardService.getDashboard(AS_OF);
        var employeeStats = dashboard.employees();
        assertThat(employeeStats.totalEmployees()).isEqualTo(11);
        assertThat(employeeStats.activeEmployees()).isEqualTo(10);
        assertThat(employeeStats.inactiveEmployees()).isEqualTo(1);
        assertThat(employeeStats.totalDepartments()).isEqualTo(3);
        assertThat(employeeStats.departmentDistribution()).extracting(HRDashboardRes.DepartmentCount::employeeCount)
                .containsExactly(0L, 9L, 2L);
        assertThat(employeeStats.recentlyJoined()).extracting(HRDashboardRes.RecentJoiner::employeeId)
                .containsExactly(present.getId(), recordedLeave.getId());
        assertThat(employeeStats.joiningThisMonth()).isEqualTo(2);

        assertThat(dashboard.todayAttendance()).isEqualTo(new AttendanceOverviewRes(
                AttendanceDayType.WORKING_DAY, true, 9, 5, 1, 2, 2, 1, 1, 1));
        assertThat(dashboard.pendingActions()).isEqualTo(new HRDashboardRes.PendingActions(1, 1, 1, 1, 1));

        var charts = dashboard.charts();
        assertThat(charts.lastSevenDays()).extracting(HRDashboardRes.DailyAttendance::date)
                .containsExactlyElementsOf(TODAY.minusDays(6).datesUntil(TODAY.plusDays(1)).toList());
        assertThat(charts.lastSevenDays()).extracting(HRDashboardRes.DailyAttendance::totalRecords)
                .containsExactly(0L, 1L, 0L, 0L, 0L, 0L, 8L);
        assertThat(charts.monthlyAttendance().totalRecords()).isEqualTo(8);
        assertThat(charts.monthlyAttendance().statusCounts()).containsEntry(AttendenceStatus.PRESENT, 2L)
                .containsEntry(AttendenceStatus.HOLIDAY, 0L);
        assertThat(charts.leaveStatusDistribution()).containsExactlyInAnyOrderEntriesOf(Map.of(
                LeaveStatus.PENDING, 1L, LeaveStatus.APPROVED, 2L, LeaveStatus.REJECTED, 1L, LeaveStatus.CANCELLED, 1L));
        assertThat(charts.joiningTrend()).extracting(HRDashboardRes.MonthlyJoining::employeeCount)
                .containsExactly(1L, 0L, 0L, 0L, 3L, 2L);

        assertThat(dashboard.upcomingHolidays()).extracting(HRDashboardRes.UpcomingHoliday::date)
                .containsExactly(TODAY, TODAY.plusDays(4));
        assertThat(dashboard.recentEmployeeActivities()).hasSize(8)
                .extracting(HRDashboardRes.EmployeeActivity::occurredAt).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(dashboard.recentEmployeeActivities().getFirst().type()).isEqualTo(HRDashboardRes.ActivityType.CHECK_OUT);

        var payrollSummary = dashboard.currentMonthPayroll();
        assertThat(payrollSummary.totalRecords()).isEqualTo(3);
        assertThat(payrollSummary.simulatedPaid()).isEqualTo(1);
        assertThat(payrollSummary.finalizedUnpaid()).isEqualTo(1);
        assertThat(payrollSummary.statusCounts()).containsEntry(PayrollStatus.CALCULATED, 1L);
        assertThat(payrollSummary.finalizedGrossEarnings()).isEqualByComparingTo("2800");
        assertThat(payrollSummary.finalizedNetPayable()).isEqualByComparingTo("2500");
    }

    @Test
    void appliesCalendarExclusionsWithoutMarkingAnyoneAbsent() {
        Department department = saveDepartment("Engineering");
        Employee employee = saveEmployee("Approved leave", department, TODAY.minusYears(1), true);
        Employee unmarked = saveEmployee("No attendance", department, TODAY.minusYears(1), true);
        WorkPolicy policy = saveWorkPolicy();
        saveHoliday(TODAY, HolidayType.COMPANY);
        saveLeave(employee, TODAY, LeaveStatus.APPROVED);
        saveLeave(employee, TODAY.plusDays(1), LeaveStatus.APPROVED);

        HRDashboardRes holiday = dashboardService.getDashboard(AS_OF);
        assertThat(holiday.todayAttendance()).isEqualTo(new AttendanceOverviewRes(
                AttendanceDayType.HOLIDAY, true, 2, 0, 0, 0, 0, 0, 0, 0));
        assertThat(holiday.recentEmployeeActivities()).extracting(HRDashboardRes.EmployeeActivity::employeeId)
                .containsExactlyInAnyOrder(employee.getId(), unmarked.getId());

        HRDashboardRes weeklyOff = dashboardService.getDashboard(AS_OF.plusDays(1));
        assertThat(weeklyOff.todayAttendance()).isEqualTo(new AttendanceOverviewRes(
                AttendanceDayType.WEEKLY_OFF, true, 2, 0, 0, 0, 0, 0, 0, 0));

        policy.setExcludeHolidays(false);
        workPolicies.save(policy);
        assertThat(dashboardService.getDashboard(AS_OF).todayAttendance().onLeave()).isEqualTo(1);
    }

    private Department saveDepartment(String name) {
        Department department = new Department();
        department.setName(name);
        return departments.save(department);
    }

    private Employee saveEmployee(String name, Department department, LocalDate joinDate, boolean enabled) {
        User user = saveUser(Role.EMPLOYEE, ApprovalStatus.APPROVED, enabled);
        user.setName(name);
        Employee employee = new Employee();
        employee.setUser(user);
        employee.setDepartment(department);
        employee.setEmployeeCode(UUID.randomUUID().toString().substring(0, 14));
        employee.setJoinDate(joinDate);
        employee.setDesignation("Developer");
        employee.setPhoneNumber("0000000000");
        employee.setAddress("Fixture address");
        return employees.save(employee);
    }

    private User saveUser(Role role, ApprovalStatus approval, boolean enabled) {
        User user = new User();
        user.setName(role.name() + " fixture");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setRole(role);
        user.setApprovalStatus(approval);
        user.setEnabled(enabled);
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private WorkPolicy saveWorkPolicy() {
        WorkPolicy policy = new WorkPolicy();
        policy.setLeaveYear(TODAY.getYear());
        policy.setWeeklyOffDays(Set.of(TODAY.plusDays(1).getDayOfWeek()));
        return workPolicies.save(policy);
    }

    private void saveHoliday(LocalDate day, HolidayType type) {
        Holiday holiday = new Holiday();
        holiday.setHolidayDate(day);
        holiday.setType(type);
        holiday.setName("Example holiday");
        holiday.setDescription("Fixture");
        holidays.save(holiday);
    }

    private void saveAttendance(Employee employee, LocalDate date, AttendenceStatus status, Integer checkInHour,
                                Integer checkOutHour, boolean late) {
        Attendance record = new Attendance();
        record.setEmployee(employee);
        record.setAttendanceDate(date);
        record.setStatus(status);
        record.setRecordSource(AttendanceRecordSource.MANUAL_CHECK_IN);
        record.setLateArrival(late);
        if (checkInHour != null) {
            record.setCheckIn(date.atTime(checkInHour, 0));
        }
        if (checkOutHour != null) {
            record.setCheckOut(date.atTime(checkOutHour, 0));
        }
        attendance.save(record);
    }

    private void saveLeave(Employee employee, LocalDate date, LeaveStatus status) {
        Leave leave = new Leave();
        leave.setEmployee(employee);
        leave.setStatus(status);
        leave.setLeaveType(LeaveType.CASUAL);
        leave.setStartDate(date);
        leave.setEndDate(date);
        leave.setAppliedAt(date.minusDays(1));
        leave.setReason("Fixture");
        leave.setChargeableDays(1);
        leaves.save(leave);
    }

    private void saveRegularization(Employee employee, RegularizationStatus status) {
        AttendanceRegularization record = new AttendanceRegularization();
        record.setEmployee(employee);
        record.setAttendanceDate(TODAY.minusDays(1));
        record.setRegularizationType(RegularizationType.MISSING_ATTENDANCE);
        record.setRegularizationStatus(status);
        record.setReason("Fixture");
        regularizations.save(record);
    }

    private void saveProfileRequest(Employee employee, ApprovalStatus status) {
        ProfileChangeRequest request = new ProfileChangeRequest();
        request.setEmployee(employee);
        request.setField(ProfileChangeRequest.Field.NAME);
        request.setProposedValue("Example name");
        request.setStatus(status);
        request.setSubmittedAt(AS_OF.minusDays(1));
        profileRequests.save(request);
    }

    private void saveDocument(Employee employee, EmployeeDocument.Status status) {
        EmployeeDocument document = new EmployeeDocument();
        document.setEmployee(employee);
        document.setType(EmployeeDocument.Type.RESUME);
        document.setFileName("example.pdf");
        document.setContentType("application/pdf");
        document.setStorageKey(UUID.randomUUID().toString());
        document.setSizeBytes(100);
        document.setUploadedAt(AS_OF.minusDays(1));
        document.setStatus(status);
        documents.save(document);
    }

    private void savePayroll(Employee employee, YearMonth month, PayrollStatus status, boolean simulated,
                             String gross, String net) {
        PayrollRecord record = new PayrollRecord(employee, month.atDay(1), "INR", AS_OF);
        BigDecimal grossAmount = new BigDecimal(gross);
        BigDecimal netAmount = new BigDecimal(net);
        record.setAmounts(grossAmount, BigDecimal.ZERO, grossAmount.subtract(netAmount), grossAmount, netAmount);
        record.setStatus(status);
        if (status == PayrollStatus.FINALIZED) {
            record.setFinalizedAt(AS_OF);
        }
        if (simulated) {
            record.setSimulatedAt(AS_OF);
        }
        payroll.save(record);
    }
}
