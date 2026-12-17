package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-reports-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportIntegrationTests {

    private static final String REPORTS = "/hr/reports/";
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 1);
    private static final String MONTH = "year=2026&month=12";
    private static final String RANGE = "from=2026-12-01&to=2026-12-31";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private DepartmentRepo departments;
    @Autowired private EmployeeRepo employees;
    @Autowired private AttendenceRepo attendance;
    @Autowired private LeaveRepo leaves;
    @Autowired private LeaveManageRepo balances;
    @Autowired private PayrollRepo payroll;

    private String hrToken;
    private String adminToken;
    private String employeeToken;
    private Department engineering;
    private Department empty;
    private Employee anita;
    private Employee ravi;
    private Employee dev;

    @BeforeEach
    void saveFixtures() {
        hrToken = bearer(saveUser("HR", "hr", Role.HR, true));
        adminToken = bearer(saveUser("Admin", "admin", Role.ADMIN, true));
        engineering = saveDepartment("Engineering", true);
        Department business = saveDepartment("Business", true);
        empty = saveDepartment("Closed Department", false);
        anita = saveEmployee("Anita", "E001", engineering, true);
        ravi = saveEmployee("Ravi", "E002", engineering, false);
        dev = saveEmployee("Dev", "B001", business, true);
        employeeToken = bearer(anita.getUser());
    }

    @Test
    void reportsRequireHrOrAdminAndValidateFiltersAndSorts() throws Exception {
        mvc.perform(get(REPORTS + "employees")).andExpect(status().isUnauthorized());
        mvc.perform(get(REPORTS + "payroll").header("Authorization", employeeToken)).andExpect(status().isForbidden());
        mvc.perform(get(REPORTS + "employees/export").header("Authorization", employeeToken))
                .andExpect(status().isForbidden());
        mvc.perform(get(REPORTS + "employees").header("Authorization", adminToken)).andExpect(status().isOk());
        for (String query : new String[]{"employees?size=101", "employees?page=-1", "employees?employeeId=0",
                "employees?sort=designation,desc", "employees?sort=employeeName,sideways", "employees?status=ACTIVE",
                "payroll?year=2026&month=13", "payroll?year=2026", "payroll?month=12", "payroll?status=PAID",
                "daily-attendance?from=2026-12-10&to=2026-12-09", "absences?from=2026-12-10",
                "leave-history?from=invalid&to=2026-12-10", "departments?employeeId=1"}) {
            mvc.perform(get(REPORTS + query).header("Authorization", hrToken)).andExpect(status().isBadRequest());
        }
        mvc.perform(get(REPORTS + "unknown/export").header("Authorization", hrToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void employeeAndDepartmentReportsUseDatabasePaginationAndShowEmptyDepartments() throws Exception {
        String filters = "?departmentId=" + engineering.getId() + "&sort=employeeName,desc&size=1";
        report("employees" + filters).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].employeeName").value("Ravi"))
                .andExpect(jsonPath("$.content[0].enabled").value(false))
                .andExpect(jsonPath("$.content[0].phoneNumber").doesNotExist());
        report("employees" + filters + "&page=1").andExpect(jsonPath("$.content[0].employeeName").value("Anita"));
        report("employees?status=ENABLED&" + RANGE)
                .andExpect(jsonPath("$.content[*].employeeName", containsInAnyOrder("Anita", "Dev")));

        report("departments?departmentId=" + engineering.getId()).andExpect(jsonPath("$.content[0].totalEmployees").value(2))
                .andExpect(jsonPath("$.content[0].enabledEmployees").value(1));
        report("departments?status=DISABLED").andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(empty.getId()))
                .andExpect(jsonPath("$.content[0].totalEmployees").value(0))
                .andExpect(jsonPath("$.content[0].enabledEmployees").value(0));
    }

    @Test
    void attendanceReportsDistinguishLateArrivalFromStatusAndAggregateBeforePaging() throws Exception {
        saveAttendance(anita, FIRST, AttendenceStatus.PRESENT, false, 490L);
        saveAttendance(anita, FIRST.plusDays(1), AttendenceStatus.HALF_DAY, true, 240L);
        saveAttendance(anita, FIRST.plusDays(2), AttendenceStatus.LATE, null, 420L);
        saveAttendance(anita, FIRST.plusDays(3), AttendenceStatus.ABSENT, null, null);
        saveAttendance(anita, FIRST.plusDays(4), AttendenceStatus.ON_LEAVE, false, null);
        saveAttendance(anita, FIRST.minusDays(1), AttendenceStatus.PRESENT, false, 600L);
        saveAttendance(ravi, FIRST, AttendenceStatus.PRESENT, false, 480L);
        saveAttendance(dev, FIRST, AttendenceStatus.ABSENT, false, null);
        String department = "&departmentId=" + engineering.getId();

        report("daily-attendance?" + RANGE + department + "&status=HALF_DAY")
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].lateArrival").value(true));
        report("late-arrivals?" + RANGE + department + "&sort=date,asc")
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].status").value("HALF_DAY"))
                .andExpect(jsonPath("$.content[1].status").value("LATE"));
        report("absences?" + RANGE + department)
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeName").value("Anita"));
        report("monthly-attendance?" + MONTH + department + "&size=1")
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].employeeName").value("Anita"))
                .andExpect(jsonPath("$.content[0].totalRecords").value(5))
                .andExpect(jsonPath("$.content[0].halfDays").value(1))
                .andExpect(jsonPath("$.content[0].absentDays").value(1))
                .andExpect(jsonPath("$.content[0].leaveDays").value(1))
                .andExpect(jsonPath("$.content[0].lateDays").value(1))
                .andExpect(jsonPath("$.content[0].lateArrivals").value(2))
                .andExpect(jsonPath("$.content[0].workingMinutes").value(1150));
        report("monthly-attendance?" + MONTH + department + "&size=1&page=1")
                .andExpect(jsonPath("$.content[0].employeeName").value("Ravi"));
    }

    @Test
    void leaveReportsUseOverlappingDatesAndPayrollUsesStoredAmountsAndSimulationState() throws Exception {
        LeaveManage balance = new LeaveManage();
        balance.setEmployee(anita);
        balance.setLeaveYear(2026);
        balance.setLeaveType(LeaveType.CASUAL);
        balance.setTotalLeaves(12);
        balance.setUsedLeaves(3);
        balance.setPendingLeaves(2);
        balances.save(balance);
        saveLeave(anita, FIRST.minusDays(2), FIRST.plusDays(1), LeaveStatus.APPROVED);
        saveLeave(anita, FIRST.plusDays(2), FIRST.plusDays(3), LeaveStatus.REJECTED);
        saveLeave(anita, FIRST.minusDays(5), FIRST.minusDays(3), LeaveStatus.APPROVED);
        savePayroll(anita, FIRST, PayrollStatus.FINALIZED, true);
        savePayroll(ravi, FIRST, PayrollStatus.CALCULATED, false);
        savePayroll(dev, FIRST.minusMonths(1), PayrollStatus.FINALIZED, true);

        report("leave-balances?year=2026&employeeId=" + anita.getId())
                .andExpect(jsonPath("$.content[0].availableLeaves").value(7));
        report("leave-history?" + RANGE + "&status=APPROVED")
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].startDate").value("2026-11-29"))
                .andExpect(jsonPath("$.content[0].reason").doesNotExist());
        report("payroll?" + MONTH + "&status=FINALIZED&sort=netPayable,desc")
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].netPayable").value(51000.25))
                .andExpect(jsonPath("$.content[0].paymentStatus").value("SIMULATED_PAID"));
        report("payroll?" + MONTH + "&employeeId=" + ravi.getId())
                .andExpect(jsonPath("$.content[0].paymentStatus").value("UNPAID"));
    }

    @Test
    void csvExportsTheFilteredReportWithUtf8QuotingAndStableColumns() throws Exception {
        saveEmployee("  +रिया, \"Sharma\"", "E003", engineering, true);
        String csv = export("employees/export?departmentId=" + engineering.getId() + "&size=1");
        assertThat(csv).startsWith("\uFEFFid,employeeCode,employeeName,departmentId,")
                .contains("\"'  +रिया, \"\"Sharma\"\"\"")
                .contains("E001", "E002", "E003").doesNotContain("B001");

        savePayroll(anita, FIRST, PayrollStatus.FINALIZED, true);
        assertThat(export("payroll/export?" + MONTH)).contains("51000.25,\"FINALIZED\",\"SIMULATED_PAID\"");
        assertThat(export("payroll/export?year=2026&month=10").lines().count()).isEqualTo(1L);
        for (String slug : new String[]{"departments", "daily-attendance", "late-arrivals", "absences",
                "monthly-attendance", "leave-balances", "leave-history"}) {
            assertThat(export(slug + "/export")).startsWith("\uFEFF");
        }
    }

    private ResultActions report(String path) throws Exception {
        return mvc.perform(get(REPORTS + path).header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
    }

    private String export(String path) throws Exception {
        String slug = path.substring(0, path.indexOf('/'));
        return report(path).andExpect(content().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"" + slug + ".csv\""))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private User saveUser(String name, String key, Role role, boolean enabled) {
        User user = new User();
        user.setName(name);
        user.setEmail(key + "@example.test");
        user.setPasswordHash("test-only");
        user.setRole(role);
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setEnabled(enabled);
        return users.save(user);
    }

    private Department saveDepartment(String name, boolean enabled) {
        Department department = new Department();
        department.setName(name);
        department.setEnabled(enabled);
        return departments.save(department);
    }

    private Employee saveEmployee(String name, String code, Department department, boolean enabled) {
        Employee employee = new Employee();
        employee.setUser(saveUser(name, code, Role.EMPLOYEE, enabled));
        employee.setDepartment(department);
        employee.setEmployeeCode(code);
        employee.setDesignation("Associate");
        employee.setJoinDate(FIRST);
        employee.setPhoneNumber("0000000000");
        employee.setAddress("Fixture address");
        return employees.save(employee);
    }

    private void saveAttendance(Employee owner, LocalDate date, AttendenceStatus status, Boolean late, Long minutes) {
        Attendance row = new Attendance();
        row.setEmployee(owner);
        row.setAttendanceDate(date);
        row.setStatus(status);
        row.setLateArrival(late);
        row.setWorkingMinutes(minutes);
        row.setRecordSource(AttendanceRecordSource.SYSTEM_GENERATED);
        attendance.save(row);
    }

    private void saveLeave(Employee owner, LocalDate start, LocalDate end, LeaveStatus status) {
        Leave leave = new Leave();
        leave.setEmployee(owner);
        leave.setLeaveType(LeaveType.CASUAL);
        leave.setStartDate(start);
        leave.setEndDate(end);
        leave.setStatus(status);
        leave.setChargeableDays(2);
        leave.setReason("Private reason");
        leaves.save(leave);
    }

    private void savePayroll(Employee owner, LocalDate period, PayrollStatus status, boolean simulated) {
        PayrollRecord record = new PayrollRecord(owner, period, "INR", FIRST.atStartOfDay());
        record.setAmounts(new BigDecimal("50000.25"), new BigDecimal("2500.00"), new BigDecimal("1500.00"),
                new BigDecimal("52500.25"), new BigDecimal("51000.25"));
        record.setStatus(status);
        if (status == PayrollStatus.FINALIZED) {
            record.setFinalizedAt(LocalDateTime.of(2026, 12, 14, 9, 0));
        }
        if (simulated) {
            record.setSimulatedAt(LocalDateTime.of(2026, 12, 14, 10, 0));
        }
        payroll.save(record);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
