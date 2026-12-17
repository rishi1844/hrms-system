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

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-lifecycle-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeLifecycleIntegrationTests {

    private static final String EMPLOYEES = "/hr/employee";
    private static final String PAYROLL = "/hr/payroll";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private DepartmentRepo departments;
    @Autowired private EmployeeRepo employees;
    @Autowired private AttendenceRepo attendance;
    @Autowired private LeaveRepo leaves;
    @Autowired private AttendancePolicyRepo policies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo assignments;
    @Autowired private WorkPolicyRepo workPolicies;
    @Autowired private PayrollRepo payroll;
    @Autowired private JwtService jwtService;

    private LocalDate today;
    private User hr;
    private String hrToken;
    private Department department;

    @BeforeEach
    void setup() {
        today = LocalDate.now(BUSINESS_ZONE);
        hr = saveUser("Lifecycle HR", Role.HR);
        hrToken = token(hr);
        department = saveDepartment("Engineering");
    }

    @Test
    void onboardsAndRecordsTransfersAndAccountStatusChanges() throws Exception {
        User employeeUser = saveUser("New hire", Role.EMPLOYEE);
        String employeeToken = token(employeeUser);
        LocalDate futureJoin = today.plusDays(7);
        long id = id(postJson(EMPLOYEES, hrToken,
                        employeeBody(employeeUser, department, null, "Associate", futureJoin, "EMP-LIFE-1"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.employmentStatus").value("ONBOARDING")));
        String employeeUrl = EMPLOYEES + "/" + id;

        mvc.perform(get("/employees/me/profile").header("Authorization", employeeToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("ONBOARDING"));
        postJson("/attendance/check-in", employeeToken, "{}").andExpect(status().isConflict());
        postJson("/leaves/apply", employeeToken, leaveBody(today.plusDays(1), today.plusDays(1)))
                .andExpect(status().isConflict());
        LocalDate prior = today.minusDays(1);
        postJson("/attendance/regularizations", employeeToken, """
                {"attendanceDate":"%s","regularizationType":"MISSING_ATTENDANCE",
                 "reqCheckIn":"%sT09:00:00","reqCheckOut":"%sT18:00:00","reason":"Fixture"}
                """.formatted(prior, prior, prior)).andExpect(status().isConflict());
        postJson(PAYROLL + "/preview", hrToken, payrollBody(id, YearMonth.from(futureJoin).minusMonths(1)))
                .andExpect(status().isBadRequest());

        Department newDept = saveDepartment("Operations");
        Employee manager = saveLegacyEmployee(saveUser("Supervisor", Role.MANAGER), today.minusYears(2));
        putJson(employeeUrl, hrToken, employeeBody(employeeUser, newDept, manager, "Engineer",
                today.minusDays(1), "EMP-LIFE-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employmentStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.departmentId").value(newDept.getId().intValue()))
                .andExpect(jsonPath("$.managerId").value(manager.getId().intValue()));
        mvc.perform(patch(employeeUrl + "/deactivate").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("INACTIVE"));
        mvc.perform(get("/employees/me/profile").header("Authorization", employeeToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(employeeUrl + "/reactivate").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("ACTIVE"));

        mvc.perform(get(employeeUrl + "/employment-history").header("Authorization", hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].event", contains(
                        "ACTIVATED", "DEACTIVATED", "EMPLOYMENT_UPDATED", "ONBOARDED")))
                .andExpect(jsonPath("$.content[2].designation").value("Engineer"))
                .andExpect(jsonPath("$.content[2].recordedByUserId").value(hr.getId().intValue()))
                .andExpect(jsonPath("$.content[3].departmentName").value(department.getName()))
                .andExpect(jsonPath("$.content[3].joinDate").value(futureJoin.toString()));
        mvc.perform(get(employeeUrl + "/employment-history").header("Authorization", employeeToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void recordsNoticeAndChecksLastDayBeforeLeaveApprovalOrExit() throws Exception {
        User user = saveUser("On notice", Role.EMPLOYEE);
        Employee employee = saveLegacyEmployee(user, today.minusYears(1));
        String employeeUrl = EMPLOYEES + "/" + employee.getId();
        String employeeToken = token(user);
        LocalDate lastDay = today.plusDays(3);
        Leave pending = savePendingLeave(employee, lastDay.plusDays(1));

        putJson(employeeUrl + "/resignation", hrToken, resignation(today, today.minusDays(1)))
                .andExpect(status().isBadRequest());
        putJson(employeeUrl + "/resignation", hrToken, resignation(today.plusDays(1), lastDay))
                .andExpect(status().isBadRequest());
        String notice = resignation(today, lastDay);
        putJson(employeeUrl + "/resignation", hrToken, notice)
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("NOTICE_PERIOD"));
        putJson(employeeUrl + "/resignation", hrToken, notice).andExpect(status().isOk());
        mvc.perform(post(employeeUrl + "/exit").header("Authorization", hrToken)).andExpect(status().isConflict());

        postJson("/leaves/apply", employeeToken, leaveBody(lastDay, lastDay.plusDays(1)))
                .andExpect(status().isConflict());
        ensureWorkPolicy(lastDay);
        postJson("/leaves/apply", employeeToken, leaveBody(lastDay, lastDay))
                .andExpect(status().isCreated());
        mvc.perform(patch("/hr/leaves/" + pending.getId() + "/approve").header("Authorization", hrToken))
                .andExpect(status().isConflict());
        assertThat(leaves.findById(pending.getId()).orElseThrow().getStatus()).isEqualTo(LeaveStatus.PENDING);

        mvc.perform(delete(employeeUrl + "/resignation").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("ACTIVE"));
        mvc.perform(get(employeeUrl + "/employment-history").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].event", contains(
                        "RESIGNATION_WITHDRAWN", "RESIGNATION_RECORDED", "BASELINE_RECORDED")));
    }

    @Test
    void closesEmploymentAndPreservesEarlierPayrollLeaveAndAttendance() throws Exception {
        User user = saveUser("Leaving employee", Role.EMPLOYEE);
        Employee employee = saveLegacyEmployee(user, today.minusYears(1));
        String employeeUrl = EMPLOYEES + "/" + employee.getId();
        String employeeToken = token(user);
        YearMonth currentMonth = YearMonth.from(today);
        YearMonth exitMonth = currentMonth.minusMonths(1);
        LocalDate lastDay = exitMonth.atEndOfMonth();
        Attendance savedAttendance = saveAttendance(employee, lastDay.minusDays(2));
        Leave savedLeave = savePendingLeave(employee, lastDay.minusDays(1));
        long pastPayroll = createPayroll(employee.getId(), exitMonth.minusMonths(1));
        movePayroll(pastPayroll, "review").andExpect(status().isOk());
        movePayroll(pastPayroll, "approve").andExpect(status().isOk());
        movePayroll(pastPayroll, "finalize").andExpect(status().isOk());

        putJson(employeeUrl, hrToken, employeeBody(user, department, null, "Developer", today, employee.getEmployeeCode()))
                .andExpect(status().isConflict());
        long outOfWindow = createPayroll(employee.getId(), currentMonth);
        movePayroll(outOfWindow, "review").andExpect(status().isOk());
        movePayroll(outOfWindow, "approve").andExpect(status().isOk());

        putJson(employeeUrl + "/resignation", hrToken, resignation(lastDay.minusDays(10), lastDay))
                .andExpect(status().isOk()).andExpect(jsonPath("$.employmentStatus").value("EXIT_PENDING"));
        postJson("/attendance/check-in", employeeToken, "{}").andExpect(status().isConflict());
        movePayroll(outOfWindow, "finalize").andExpect(status().isBadRequest());

        mvc.perform(post(employeeUrl + "/exit").header("Authorization", hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employmentStatus").value("EXITED"))
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.exitedAt").exists());
        mvc.perform(post(employeeUrl + "/exit").header("Authorization", hrToken)).andExpect(status().isOk());
        mvc.perform(get(employeeUrl + "/employment-history").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[*].event", contains(
                        "EXITED", "RESIGNATION_RECORDED", "BASELINE_RECORDED")));
        mvc.perform(patch(employeeUrl + "/reactivate").header("Authorization", hrToken)).andExpect(status().isConflict());
        mvc.perform(get("/employees/me/profile").header("Authorization", employeeToken))
                .andExpect(status().isUnauthorized());

        postJson(PAYROLL + "/preview", hrToken, payrollBody(employee.getId(), currentMonth))
                .andExpect(status().isBadRequest());
        long finalMonthPayroll = createPayroll(employee.getId(), exitMonth);
        movePayroll(finalMonthPayroll, "review").andExpect(status().isOk());
        movePayroll(finalMonthPayroll, "approve").andExpect(status().isOk());
        movePayroll(finalMonthPayroll, "finalize").andExpect(status().isOk());
        movePayroll(pastPayroll, "simulate-payment").andExpect(status().isOk());

        assertThat(attendance.existsById(savedAttendance.getId())).isTrue();
        assertThat(leaves.existsById(savedLeave.getId())).isTrue();
        assertThat(payroll.findById(pastPayroll).orElseThrow().getStatus()).isEqualTo(PayrollStatus.FINALIZED);
    }

    @Test
    void generatesAttendanceOnlyWithinEligibleEmploymentDates() throws Exception {
        LocalDate joinDate = today.minusDays(6);
        LocalDate lastDay = today.minusDays(3);
        Employee exited = saveLegacyEmployee(saveUser("Exited worker", Role.EMPLOYEE), joinDate);
        Employee inactive = saveLegacyEmployee(saveUser("Inactive worker", Role.EMPLOYEE), joinDate);
        Employee future = saveLegacyEmployee(saveUser("Future worker", Role.EMPLOYEE), today.plusDays(1));
        Shift shift = saveShift();
        assignShift(exited, shift, joinDate.minusDays(1));
        assignShift(inactive, shift, joinDate.minusDays(1));
        assignShift(future, shift, joinDate.minusDays(1));

        putJson(EMPLOYEES + "/" + exited.getId() + "/resignation", hrToken, resignation(joinDate, lastDay))
                .andExpect(status().isOk());
        mvc.perform(post(EMPLOYEES + "/" + exited.getId() + "/exit").header("Authorization", hrToken))
                .andExpect(status().isOk());
        mvc.perform(patch(EMPLOYEES + "/" + inactive.getId() + "/deactivate").header("Authorization", hrToken))
                .andExpect(status().isOk());
        ensureWorkPolicy(lastDay);

        generate(joinDate.minusDays(1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(0));
        generate(lastDay).andExpect(status().isOk()).andExpect(jsonPath("$.generatedRecords").value(1));
        generate(lastDay.plusDays(1)).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(0));
        assertThat(attendance.existsByEmployee_IdAndAttendanceDate(exited.getId(), lastDay)).isTrue();
        assertThat(attendance.existsByEmployee_IdAndAttendanceDate(inactive.getId(), lastDay)).isFalse();
        assertThat(attendance.existsByEmployee_IdAndAttendanceDate(future.getId(), lastDay)).isFalse();
    }

    private ResultActions generate(LocalDate date) throws Exception {
        return mvc.perform(post("/hr/attendance-management/generate").header("Authorization", hrToken)
                .param("date", date.toString()));
    }

    private String employeeBody(User user, Department dept, Employee manager, String designation,
                                LocalDate joinDate, String employeeCode) {
        return """
                {"userId":%d,"departmentId":%d,"managerId":%s,"designation":"%s",
                 "joinDate":"%s","employeeCode":"%s","phoneNumber":"9876543210","address":"Fixture address"}
                """.formatted(user.getId(), dept.getId(), manager == null ? null : manager.getId(),
                designation, joinDate, employeeCode);
    }

    private String resignation(LocalDate date, LocalDate lastDay) {
        return """
                {"resignationDate":"%s","lastWorkingDate":"%s"}
                """.formatted(date, lastDay);
    }

    private String leaveBody(LocalDate start, LocalDate end) {
        return """
                {"leaveType":"UNPAID","startDate":"%s","endDate":"%s","reason":"Fixture"}
                """.formatted(start, end);
    }

    private long createPayroll(long employeeId, YearMonth month) throws Exception {
        return id(postJson(PAYROLL, hrToken, payrollBody(employeeId, month)).andExpect(status().isCreated()));
    }

    private String payrollBody(long employeeId, YearMonth month) {
        return """
                {"employeeId":%d,"year":%d,"month":%d,"amounts":{"baseSalary":10000}}
                """.formatted(employeeId, month.getYear(), month.getMonthValue());
    }

    private ResultActions movePayroll(long id, String action) throws Exception {
        return mvc.perform(post(PAYROLL + "/" + id + "/" + action).header("Authorization", hrToken));
    }

    private User saveUser(String name, Role role) {
        User user = new User();
        user.setName(name);
        user.setRole(role);
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        return users.save(user);
    }

    private Department saveDepartment(String name) {
        Department item = new Department();
        item.setName(name + " " + UUID.randomUUID());
        return departments.save(item);
    }

    private Employee saveLegacyEmployee(User user, LocalDate joinDate) {
        Employee employee = new Employee();
        employee.setUser(user);
        employee.setDepartment(department);
        employee.setEmployeeCode(UUID.randomUUID().toString().substring(0, 15));
        employee.setDesignation("Developer");
        employee.setJoinDate(joinDate);
        employee.setPhoneNumber("0000000000");
        employee.setAddress("Legacy fixture address");
        return employees.save(employee);
    }

    private Leave savePendingLeave(Employee employee, LocalDate date) {
        Leave leave = new Leave();
        leave.setEmployee(employee);
        leave.setLeaveType(LeaveType.UNPAID);
        leave.setStartDate(date);
        leave.setEndDate(date);
        leave.setChargeableDays(1);
        leave.setReason("Fixture");
        leave.setAppliedAt(date.minusDays(1));
        return leaves.save(leave);
    }

    private Attendance saveAttendance(Employee employee, LocalDate date) {
        Attendance record = new Attendance();
        record.setEmployee(employee);
        record.setAttendanceDate(date);
        record.setStatus(AttendenceStatus.PRESENT);
        record.setRecordSource(AttendanceRecordSource.MANUAL_CHECK_IN);
        record.setCheckIn(date.atTime(9, 0));
        record.setCheckOut(date.atTime(18, 0));
        return attendance.save(record);
    }

    private Shift saveShift() {
        AttendancePolicy policy = new AttendancePolicy();
        policy.setName("Generation " + UUID.randomUUID());
        policy.setLateGraceMinutes(10);
        policy.setMinimumFullDayMinutes(480);
        policy.setMinimumHalfDayMinutes(240);
        Shift shift = new Shift();
        shift.setName("Lifecycle shift " + UUID.randomUUID());
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(18, 0));
        shift.setAttendancePolicy(policies.save(policy));
        return shifts.save(shift);
    }

    private void assignShift(Employee employee, Shift shift, LocalDate date) {
        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(employee);
        assignment.setShift(shift);
        assignment.setAssignedBy(hr);
        assignment.setEffectiveFrom(date);
        assignments.save(assignment);
    }

    private void ensureWorkPolicy(LocalDate date) {
        if (!workPolicies.existsByLeaveYear(date.getYear())) {
            WorkPolicy policy = new WorkPolicy();
            policy.setLeaveYear(date.getYear());
            workPolicies.save(policy);
        }
    }

    private long id(ResultActions result) throws Exception {
        Number value = com.jayway.jsonpath.JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return value.longValue();
    }

    private String token(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private ResultActions postJson(String url, String token, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions putJson(String url, String token, String body) throws Exception {
        return mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
