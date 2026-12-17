package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.AuditLogService;
import com.hrms_backend.Service.JwtService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.IllegalTransactionStateException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-audit-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuditLogIntegrationTests {

    private static final String LOGS = "/hr/audit-logs";
    private static final String EMPLOYEES = "/hr/employee";
    private static final String CORRECTIONS = "/attendance/regularizations";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private DepartmentRepo departments;
    @Autowired private LeaveManageRepo balances;
    @Autowired private EmployeeRepo employees;
    @Autowired private AuditLogRepo auditLogs;
    @Autowired private AuditLogService auditService;
    @Autowired private AttendancePolicyRepo attendancePolicies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo assignments;
    @Autowired private WorkPolicyRepo workPolicies;

    private User hr;
    private User admin;
    private User employee;
    private Department department;

    @BeforeEach
    void setup() {
        hr = saveUser(Role.HR);
        admin = saveUser(Role.ADMIN);
        employee = saveUser(Role.EMPLOYEE);
        Department fixture = new Department();
        fixture.setName("Audit " + UUID.randomUUID());
        department = departments.save(fixture);
    }

    @Test
    void listsOnlyForHrAndAdminWithStablePagingAndInclusiveDates() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 12);
        var endOfDay = day.atTime(23, 59, 59, 999_999_000);
        auditLogs.save(new AuditLog(AuditAction.EMPLOYEE_CREATED, 42L, hr, day.atStartOfDay()));
        auditLogs.save(new AuditLog(AuditAction.EMPLOYEE_UPDATED, 42L, hr, endOfDay));
        AuditLog latest = auditLogs.save(new AuditLog(AuditAction.EMPLOYEE_ACTIVATED, 42L, hr, endOfDay));
        auditLogs.save(new AuditLog(AuditAction.EMPLOYEE_DEACTIVATED, 42L, admin, endOfDay));
        auditLogs.save(new AuditLog(AuditAction.EMPLOYEE_DEACTIVATED, 42L, hr, day.plusDays(1).atStartOfDay()));
        auditLogs.save(new AuditLog(AuditAction.LEAVE_APPROVED, 42L, hr, day.atStartOfDay()));

        mvc.perform(get(LOGS)).andExpect(status().isUnauthorized());
        mvc.perform(get(LOGS).header("Authorization", bearer(employee))).andExpect(status().isForbidden());
        mvc.perform(get(LOGS).header("Authorization", bearer(saveUser(Role.MANAGER)))).andExpect(status().isForbidden());
        String filter = "?entityType=EMPLOYEE&entityId=42&actorUserId=" + hr.getId() + "&from=" + day + "&to=" + day;
        list(filter + "&size=1", admin)
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].id").value(latest.getId()))
                .andExpect(jsonPath("$.content[0].actorUserId").value(hr.getId()))
                .andExpect(jsonPath("$.content[0].actor").doesNotExist());
        list(filter + "&size=1&page=1", hr).andExpect(jsonPath("$.content[0].action").value("EMPLOYEE_UPDATED"));
        list(filter + "&action=EMPLOYEE_CREATED", hr)
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].description").value("Created an employee record."));
        for (String badFilter : new String[]{"?size=101", "?page=-1", "?entityId=0", "?action=UNKNOWN",
                "?from=2026-12-12&to=2026-12-11", "?from=invalid"}) {
            mvc.perform(get(LOGS + badFilter).header("Authorization", bearer(hr))).andExpect(status().isBadRequest());
        }
        mvc.perform(post(LOGS).header("Authorization", bearer(hr))).andExpect(status().isMethodNotAllowed());
        assertThatThrownBy(() -> auditService.record(AuditAction.EMPLOYEE_CREATED, 42L, hr.getId()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void auditsEmployeeLifecycleDirectProfileAndContactOnlyUpdatesWithoutCopiesOfPersonalData() throws Exception {
        String createBody = """
                {"userId":%d,"employeeCode":"%s","departmentId":%d,"designation":"Engineer",
                 "joinDate":"2025-01-01","phoneNumber":"1234567890","address":"Private address"}
                """.formatted(employee.getId(), UUID.randomUUID().toString().substring(0, 12), department.getId());
        long employeeId = id(mvc.perform(post(EMPLOYEES).header("Authorization", bearer(hr))
                .contentType(MediaType.APPLICATION_JSON).content(createBody)));
        String target = EMPLOYEES + "/" + employeeId;
        String updated = createBody.replace("Private address", "New private address");
        mvc.perform(put(target).header("Authorization", bearer(hr)).contentType(MediaType.APPLICATION_JSON).content(updated))
                .andExpect(status().isOk());
        mvc.perform(put(target).header("Authorization", bearer(hr)).contentType(MediaType.APPLICATION_JSON).content(updated))
                .andExpect(status().isOk());
        mvc.perform(put("/hr/employee-profiles/" + employeeId).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"name":"Renamed Employee","personal":{"phoneNumber":"1234567890",
                                "currentAddress":"New private address","personalEmail":"private@example.test"}}
                                """))
                .andExpect(status().isOk());
        for (String action : new String[]{"deactivate", "reactivate"}) {
            mvc.perform(patch(target + "/" + action).header("Authorization", bearer(admin))).andExpect(status().isOk());
        }
        LocalDate yesterday = LocalDate.now(BUSINESS_ZONE).minusDays(1);
        String resignation = """
                {"resignationDate":"%s","lastWorkingDate":"%s"}
                """.formatted(yesterday, yesterday);
        mvc.perform(put(target + "/resignation").header("Authorization", bearer(hr))
                        .contentType(MediaType.APPLICATION_JSON).content(resignation))
                .andExpect(status().isOk());
        mvc.perform(delete(target + "/resignation").header("Authorization", bearer(hr))).andExpect(status().isOk());
        mvc.perform(put(target + "/resignation").header("Authorization", bearer(hr))
                        .contentType(MediaType.APPLICATION_JSON).content(resignation))
                .andExpect(status().isOk());
        mvc.perform(post(target + "/exit").header("Authorization", bearer(hr))).andExpect(status().isOk());
        mvc.perform(post(target + "/exit").header("Authorization", bearer(hr))).andExpect(status().isOk());

        String json = list("?entityType=EMPLOYEE&entityId=" + employeeId, admin)
                .andExpect(jsonPath("$.content[*].action", contains("EMPLOYEE_EXIT_COMPLETED",
                        "EMPLOYEE_RESIGNATION_RECORDED", "EMPLOYEE_RESIGNATION_WITHDRAWN", "EMPLOYEE_RESIGNATION_RECORDED",
                        "EMPLOYEE_ACTIVATED", "EMPLOYEE_DEACTIVATED", "EMPLOYEE_PROFILE_UPDATED",
                        "EMPLOYEE_UPDATED", "EMPLOYEE_CREATED")))
                .andExpect(jsonPath("$.content[4].actorUserId").value(admin.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("Private address", "New private address", "1234567890",
                "private@example.test", "Renamed Employee", "test-only");
    }

    @Test
    void auditsOnlyValidBalanceAdjustmentsAndKeepsReasonsInTheBusinessHistory() throws Exception {
        Employee owner = saveEmployee();
        LeaveManage balance = new LeaveManage();
        balance.setEmployee(owner);
        balance.setLeaveType(LeaveType.CASUAL);
        balance.setLeaveYear(2026);
        balance.setTotalLeaves(12);
        balance.setUsedLeaves(5);
        Long balanceId = balances.save(balance).getId();
        String route = "/hr/leave-balances/" + balanceId + "/adjust";
        for (int adjustment : new int[]{-8, 2}) {
            mvc.perform(patch(route).header("Authorization", bearer(hr)).contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"adjustmentDays":%d,"reason":"Private leave adjustment note"}
                                    """.formatted(adjustment)))
                    .andExpect(status().is(adjustment == 2 ? 200 : 400));
        }

        String json = list("?entityType=LEAVE_BALANCE&entityId=" + balanceId, hr)
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].action").value("LEAVE_BALANCE_ADJUSTED"))
                .andExpect(jsonPath("$.content[0].actorUserId").value(hr.getId()))
                .andReturn().getResponse().getContentAsString();
        assertThat(json).doesNotContain("Private leave adjustment note");
        assertThat(balances.findById(balanceId).orElseThrow().getTotalLeaves()).isEqualTo(14);
    }

    @Test
    void attributesAttendanceSubmissionAndCancellationToTheEmployee() throws Exception {
        Employee owner = saveEmployee();
        LocalDate day = LocalDate.now(BUSINESS_ZONE).minusDays(2);
        assignShiftAndWorkPolicy(owner, day);
        String payload = """
                {"attendanceDate":"%s","regularizationType":"MISSING_ATTENDANCE","reqCheckIn":"%sT09:00:00",
                 "reqCheckOut":"%sT18:00:00","reason":"Private attendance note"}
                """.formatted(day, day, day);
        long requestId = id(mvc.perform(post(CORRECTIONS).header("Authorization", bearer(employee))
                .contentType(MediaType.APPLICATION_JSON).content(payload)));
        mvc.perform(patch(CORRECTIONS + "/" + requestId + "/cancel").header("Authorization", bearer(employee)))
                .andExpect(status().isOk());
        mvc.perform(patch(CORRECTIONS + "/" + requestId + "/cancel").header("Authorization", bearer(employee)))
                .andExpect(status().isConflict());

        list("?entityType=ATTENDANCE_REGULARIZATION&entityId=" + requestId + "&actorUserId=" + employee.getId(), admin)
                .andExpect(jsonPath("$.content[*].action", contains(
                        "ATTENDANCE_REGULARIZATION_CANCELLED", "ATTENDANCE_REGULARIZATION_SUBMITTED")));
    }

    private ResultActions list(String filter, User viewer) throws Exception {
        return mvc.perform(get(LOGS + filter).header("Authorization", bearer(viewer)))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"));
    }

    private long id(ResultActions response) throws Exception {
        Number value = JsonPath.read(response.andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.id");
        return value.longValue();
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setName("Audit fixture");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setRole(role);
        return users.save(user);
    }

    private Employee saveEmployee() {
        Employee entry = new Employee();
        entry.setUser(employee);
        entry.setDepartment(department);
        entry.setEmployeeCode(UUID.randomUUID().toString().substring(0, 12));
        entry.setDesignation("Engineer");
        entry.setJoinDate(LocalDate.of(2025, 1, 1));
        entry.setPhoneNumber("1234567890");
        entry.setAddress("Private address");
        return employees.save(entry);
    }

    private void assignShiftAndWorkPolicy(Employee owner, LocalDate day) {
        AttendancePolicy attendancePolicy = new AttendancePolicy();
        attendancePolicy.setName("Audit policy");
        attendancePolicy.setLateGraceMinutes(15);
        attendancePolicy.setMinimumFullDayMinutes(480);
        attendancePolicy.setMinimumHalfDayMinutes(240);
        Shift shift = new Shift();
        shift.setName("Audit shift");
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(18, 0));
        shift.setAttendancePolicy(attendancePolicies.save(attendancePolicy));
        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(owner);
        assignment.setShift(shifts.save(shift));
        assignment.setAssignedBy(hr);
        assignment.setEffectiveFrom(day);
        assignments.save(assignment);

        WorkPolicy workPolicy = new WorkPolicy();
        workPolicy.setLeaveYear(day.getYear());
        workPolicies.save(workPolicy);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
