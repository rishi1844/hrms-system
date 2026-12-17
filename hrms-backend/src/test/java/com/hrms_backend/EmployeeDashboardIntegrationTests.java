package com.hrms_backend;

import com.hrms_backend.DTO.EmployeeDashboardRes;
import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.EmployeeDashboardService;
import com.hrms_backend.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-dashboard-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeDashboardIntegrationTests {

    private static final String DASHBOARD = "/employees/me/dashboard";
    private static final String PHOTO = "/employees/me/profile/photo";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Autowired private MockMvc mvc;
    @Autowired private EmployeeDashboardService dashboardService;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private DepartmentRepo departments;
    @Autowired private EmployeeRepo employees;
    @Autowired private EmployeeProfileRepo profiles;
    @Autowired private AttendancePolicyRepo attendancePolicies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo assignments;
    @Autowired private AttendenceRepo attendance;
    @Autowired private WorkPolicyRepo workPolicies;
    @Autowired private HolidayRepo holidays;
    @Autowired private LeaveManageRepo balances;
    @Autowired private LeaveRepo leaves;
    @Autowired private AttendanceRegularizationRepo regularizations;
    @Autowired private PayrollRepo payroll;

    private Department department;
    private Employee employee;
    private Employee other;

    @BeforeEach
    void createEmployees() {
        Department fixture = new Department();
        fixture.setName("Dashboard " + UUID.randomUUID());
        department = departments.save(fixture);
        other = employee("Example Manager", Role.MANAGER, null);
        employee = employee("Example Employee", Role.EMPLOYEE, other);
    }

    @Test
    void returnsDashboardWithBoundedPreviewsAndTheLatestFinalizedPayroll() throws Exception {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        YearMonth month = YearMonth.from(today);
        assignShift(employee, today);
        EmployeeProfile profile = new EmployeeProfile(employee);
        profile.setPersonalEmail("private@example.test");
        profile.setPhotoKey(UUID.randomUUID().toString());
        profile.setPhotoContentType("image/png");
        profiles.save(profile);

        saveAttendance(employee, today, AttendenceStatus.PRESENT, 475, null);
        saveAttendance(other, today, AttendenceStatus.ABSENT, 0, null);
        saveBalance(employee, today.getYear(), 12, 3, 2);
        saveBalance(other, today.getYear(), 30, 10, 5);
        for (int index = 0; index < 6; index++) {
            saveLeave(employee, today.plusDays(index + 1), today.minusDays(index), LeaveStatus.PENDING);
            saveRegularization(employee, today.minusDays(index), RegularizationStatus.PENDING);
        }
        saveLeave(employee, today.minusDays(1), today, LeaveStatus.APPROVED);
        saveLeave(other, today.plusDays(1), today, LeaveStatus.PENDING);
        saveRegularization(other, today, RegularizationStatus.PENDING);
        saveRegularization(employee, today.minusDays(6), RegularizationStatus.APPROVED);

        savePayroll(employee, month.minusMonths(2), PayrollStatus.FINALIZED, false);
        PayrollRecord latest = savePayroll(employee, month.minusMonths(1), PayrollStatus.FINALIZED, true);
        savePayroll(employee, month, PayrollStatus.CALCULATED, false);
        savePayroll(other, month, PayrollStatus.FINALIZED, true);

        mvc.perform(get(DASHBOARD).header("Authorization", token(employee.getUser())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath("$.employee.name").value("Example Employee"))
                .andExpect(jsonPath("$.employee.employeeCode").value(employee.getEmployeeCode()))
                .andExpect(jsonPath("$.employee.photoUrl").value(PHOTO))
                .andExpect(jsonPath("$.employee.reportingManager.name").value("Example Manager"))
                .andExpect(jsonPath("$.employee.department.name").value(department.getName()))
                .andExpect(jsonPath("$.employee.designation").value("Developer"))
                .andExpect(jsonPath("$.employee.personalEmail").doesNotExist())
                .andExpect(jsonPath("$.assignedShift.name").value("Dashboard Shift " + employee.getId()))
                .andExpect(jsonPath("$.todayAttendance.status").value("PRESENT"))
                .andExpect(jsonPath("$.todayAttendance.checkIn").value(today + "T09:00:00"))
                .andExpect(jsonPath("$.todayAttendance.checkOut").value(today + "T16:55:00"))
                .andExpect(jsonPath("$.monthlyAttendance.presentDays").value(1))
                .andExpect(jsonPath("$.monthlyAttendance.absentDays").value(0))
                .andExpect(jsonPath("$.monthlyAttendance.totalWorkingMinutes").value(475))
                .andExpect(jsonPath("$.monthlyAttendance.totalWorkingHours").value(7.92))
                .andExpect(jsonPath("$.leave.balances[0].usedLeaves").value(3))
                .andExpect(jsonPath("$.leave.balances[0].availableLeaves").value(7))
                .andExpect(jsonPath("$.leave.pendingApplications").value(6))
                .andExpect(jsonPath("$.leave.recentRequests.length()").value(5))
                .andExpect(jsonPath("$.leave.recentRequests[0].appliedAt").value(today.toString()))
                .andExpect(jsonPath("$.leave.recentRequests[0].status").value("APPROVED"))
                .andExpect(jsonPath("$.leave.recentPendingRequests.length()").value(5))
                .andExpect(jsonPath("$.leave.recentPendingRequests[0].status").value("PENDING"))
                .andExpect(jsonPath("$.attendanceRegularizations.pendingCount").value(6))
                .andExpect(jsonPath("$.attendanceRegularizations.recentPendingRequests.length()").value(5))
                .andExpect(jsonPath("$.latestFinalizedPayroll.id").value(latest.getId().intValue()))
                .andExpect(jsonPath("$.latestFinalizedPayroll.paymentStatus").value("SIMULATED_PAID"))
                .andExpect(jsonPath("$.latestFinalizedPayroll.netPayable").value(51000));
    }

    @Test
    void usesTheAuthenticatedEmployeeAndHandlesAnEmptyHistory() throws Exception {
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        saveAttendance(other, today, AttendenceStatus.ABSENT, 0, null);
        savePayroll(other, YearMonth.from(today), PayrollStatus.FINALIZED, false);

        mvc.perform(get(DASHBOARD)).andExpect(status().isUnauthorized());
        mvc.perform(get(DASHBOARD).header("Authorization", token(user("Account without profile", Role.EMPLOYEE))))
                .andExpect(status().isNotFound());
        mvc.perform(get(DASHBOARD).header("Authorization", token(employee.getUser()))
                        .param("employeeId", other.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employee.employeeId").value(employee.getId().intValue()))
                .andExpect(jsonPath("$.todayAttendance.status").value("NOT_MARKED"))
                .andExpect(jsonPath("$.todayAttendance.checkIn").isEmpty())
                .andExpect(jsonPath("$.assignedShift").isEmpty())
                .andExpect(jsonPath("$.monthlyAttendance.totalAttendanceRecords").value(0))
                .andExpect(jsonPath("$.monthlyAttendance.absentDays").value(0))
                .andExpect(jsonPath("$.leave.balances").isEmpty())
                .andExpect(jsonPath("$.latestFinalizedPayroll").isEmpty())
                .andExpect(jsonPath("$.attendanceRegularizations.pendingCount").value(0));
    }

    @Test
    void summarizesOnlyTheCurrentMonthAndUsesEachYearsWeeklyOffPolicy() {
        LocalDate day = LocalDate.of(2090, 12, 31);
        LocalDate nextYear = day.plusDays(1);
        saveWorkPolicy(day);
        saveWorkPolicy(nextYear);
        saveHoliday(day.minusDays(1), "Past holiday");
        saveHoliday(day, "Year-end holiday");
        for (int offset = 1; offset <= 6; offset++) {
            saveHoliday(day.plusDays(offset), "Upcoming holiday " + offset);
        }

        saveAttendance(employee, day.minusMonths(1), AttendenceStatus.ABSENT, 0, null);
        saveAttendance(employee, day.minusDays(4), AttendenceStatus.PRESENT, 465, null);
        saveAttendance(employee, day.minusDays(3), AttendenceStatus.ABSENT, 0, null);
        saveAttendance(employee, day.minusDays(2), AttendenceStatus.LATE, 442, null);
        saveAttendance(employee, day.minusDays(1), AttendenceStatus.HALF_DAY, 250, null);
        Leave approved = saveLeave(employee, day, day.minusDays(2), LeaveStatus.APPROVED);
        saveAttendance(employee, day, AttendenceStatus.ON_LEAVE, 0, approved);
        saveAttendance(employee, nextYear, AttendenceStatus.PRESENT, 480, null);
        saveBalance(employee, day.getYear(), 10, 3, 1);
        saveBalance(employee, nextYear.getYear(), 20, 0, 0);

        EmployeeDashboardRes dashboard = dashboardService.getMyDashboard(employee.getUser().getEmail(), day, PHOTO);
        var month = dashboard.monthlyAttendance();
        assertThat(dashboard.todayAttendance().status()).isEqualTo("ON_LEAVE");
        assertThat(month.totalAttendanceRecords()).isEqualTo(5);
        assertThat(month.presentDays()).isEqualTo(1);
        assertThat(month.absentDays()).isEqualTo(1);
        assertThat(month.lateDays()).isEqualTo(1);
        assertThat(month.halfDays()).isEqualTo(1);
        assertThat(month.leaveDays()).isEqualTo(1);
        assertThat(month.totalWorkingMinutes()).isEqualTo(1157);
        assertThat(month.totalWorkingHours()).isEqualByComparingTo("19.28");
        assertThat(dashboard.leave().balanceYear()).isEqualTo(2090);
        assertThat(dashboard.leave().balances()).singleElement().satisfies(balance ->
                assertThat(balance.availableLeaves()).isEqualTo(6));
        assertThat(dashboard.upcomingHolidays()).extracting(EmployeeDashboardRes.Holiday::date)
                .containsExactly(day, nextYear, day.plusDays(2), day.plusDays(3), day.plusDays(4));
        assertThat(dashboard.upcomingWeeklyOffs()).containsExactly(day, nextYear, nextYear.plusWeeks(1),
                nextYear.plusWeeks(2), nextYear.plusWeeks(3), nextYear.plusWeeks(4));
    }

    private Employee employee(String name, Role role, Employee manager) {
        Employee record = new Employee();
        record.setUser(user(name, role));
        record.setEmployeeCode(UUID.randomUUID().toString().substring(0, 16));
        record.setDepartment(department);
        record.setManager(manager);
        record.setDesignation("Developer");
        record.setJoinDate(LocalDate.of(2020, 1, 1));
        record.setPhoneNumber("0000000000");
        record.setAddress("Fixture address");
        return employees.save(record);
    }

    private User user(String name, Role role) {
        User record = new User();
        record.setName(name);
        record.setEmail(UUID.randomUUID() + "@example.test");
        record.setPasswordHash("test-only");
        record.setRole(role);
        record.setApprovalStatus(ApprovalStatus.APPROVED);
        return users.save(record);
    }

    private String token(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private void assignShift(Employee owner, LocalDate start) {
        AttendancePolicy policy = new AttendancePolicy();
        policy.setName("Dashboard Policy " + owner.getId());
        policy.setLateGraceMinutes(10);
        policy.setMinimumFullDayMinutes(450);
        policy.setMinimumHalfDayMinutes(240);

        Shift shift = new Shift();
        shift.setName("Dashboard Shift " + owner.getId());
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(17, 0));
        shift.setAttendancePolicy(attendancePolicies.save(policy));

        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(owner);
        assignment.setShift(shifts.save(shift));
        assignment.setEffectiveFrom(start);
        assignment.setAssignedBy(other.getUser());
        assignments.save(assignment);
    }

    private void saveAttendance(Employee owner, LocalDate date, AttendenceStatus status, long minutes, Leave leave) {
        Attendance record = new Attendance();
        record.setEmployee(owner);
        record.setAttendanceDate(date);
        record.setStatus(status);
        record.setWorkingMinutes(minutes);
        record.setRecordSource(AttendanceRecordSource.SYSTEM_GENERATED);
        record.setLeave(leave);
        if (minutes > 0) {
            record.setCheckIn(date.atTime(9, 0));
            record.setCheckOut(record.getCheckIn().plusMinutes(minutes));
        }
        attendance.save(record);
    }

    private void saveBalance(Employee owner, int year, int total, int used, int pending) {
        LeaveManage record = new LeaveManage();
        record.setEmployee(owner);
        record.setLeaveType(LeaveType.CASUAL);
        record.setLeaveYear(year);
        record.setTotalLeaves(total);
        record.setUsedLeaves(used);
        record.setPendingLeaves(pending);
        balances.save(record);
    }

    private Leave saveLeave(Employee owner, LocalDate date, LocalDate appliedAt, LeaveStatus status) {
        Leave record = new Leave();
        record.setEmployee(owner);
        record.setLeaveType(LeaveType.CASUAL);
        record.setStartDate(date);
        record.setEndDate(date);
        record.setAppliedAt(appliedAt);
        record.setStatus(status);
        record.setReason("Fixture leave");
        record.setChargeableDays(1);
        return leaves.save(record);
    }

    private void saveRegularization(Employee owner, LocalDate date, RegularizationStatus status) {
        AttendanceRegularization record = new AttendanceRegularization();
        record.setEmployee(owner);
        record.setAttendanceDate(date);
        record.setRegularizationType(RegularizationType.MISSING_ATTENDANCE);
        record.setRegularizationStatus(status);
        record.setReason("Fixture regularization");
        regularizations.save(record);
    }

    private PayrollRecord savePayroll(Employee owner, YearMonth month, PayrollStatus status, boolean simulated) {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE);
        PayrollRecord record = new PayrollRecord(owner, month.atDay(1), "INR", now);
        record.setAmounts(new BigDecimal("50000"), new BigDecimal("2500"), new BigDecimal("1500"),
                new BigDecimal("52500"), new BigDecimal("51000"));
        record.setStatus(status);
        if (status == PayrollStatus.FINALIZED) {
            record.setFinalizedAt(now);
        }
        if (simulated) {
            record.setSimulatedAt(now);
        }
        return payroll.save(record);
    }

    private void saveWorkPolicy(LocalDate sample) {
        WorkPolicy policy = new WorkPolicy();
        policy.setLeaveYear(sample.getYear());
        policy.setWeeklyOffDays(Set.of(sample.getDayOfWeek()));
        workPolicies.save(policy);
    }

    private void saveHoliday(LocalDate date, String name) {
        Holiday holiday = new Holiday();
        holiday.setHolidayDate(date);
        holiday.setName(name);
        holiday.setDescription("Fixture holiday");
        holiday.setType(HolidayType.COMPANY);
        holidays.save(holiday);
    }
}
