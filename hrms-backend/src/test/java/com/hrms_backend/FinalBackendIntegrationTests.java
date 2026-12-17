package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.DailyAttendanceService;
import com.hrms_backend.Service.JwtService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:hrms-final-${random.uuid};MODE=MySQL",
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true",
        "hrms.cors.allowed-origins=http://localhost:5173"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FinalBackendIntegrationTests {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final String LOCAL_ORIGIN = "http://localhost:5173";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwt;
    @Autowired private UserRepository users;
    @Autowired private EmployeeRepo employees;
    @Autowired private DepartmentRepo departments;
    @Autowired private AttendancePolicyRepo attendancePolicies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo assignments;
    @Autowired private WorkPolicyRepo workPolicies;
    @Autowired private LeaveRepo leaves;
    @Autowired private LeaveManageRepo balances;
    @Autowired private AttendenceRepo attendance;
    @Autowired private DailyAttendanceService dailyAttendance;
    @LocalServerPort private int port;

    @Test
    void registrationLoginApprovalAndDeactivationHonorTheExistingAccessRules() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String password = "Local-fixture-42!";
        String registration = """
                {"name":"Example User","email":"%s","password":"%s","role":"ADMIN"}
                """.formatted(email, password);
        mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON)
                        .content(registration.replace("Example User", "X".repeat(101))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.name").exists());
        long userId = id(mvc.perform(post("/users/register").contentType(MediaType.APPLICATION_JSON).content(registration))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist()));
        login(email, "wrong-password").andExpect(status().isUnauthorized());
        String loginBody = login(email, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = "Bearer " + JsonPath.<String>read(loginBody, "$.jwtToken");
        mvc.perform(get("/users/me").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(get("/notifications/me").header("Authorization", token)).andExpect(status().isOk());

        User hr = saveUser(Role.HR);
        mvc.perform(patch("/hr/approval/{id}/approve", userId).header("Authorization", bearer(hr)))
                .andExpect(status().isOk());
        mvc.perform(get("/users/me").header("Authorization", token)).andExpect(status().isOk());
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/hr/audit-logs"))
                    .header(HttpHeaders.AUTHORIZATION, token).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.discarding());
            assertThat(response.statusCode()).isEqualTo(403);
        }
        mvc.perform(get("/no-such-endpoint").header("Authorization", token)).andExpect(status().isNotFound());

        User disabled = users.findById(userId).orElseThrow();
        disabled.setEnabled(false);
        users.save(disabled);
        login(email, password).andExpect(status().isUnauthorized());
        mvc.perform(get("/users/me").header("Authorization", token)).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerDescribesBearerAuthAndReactPreflightUsesConfiguredOrigins() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/hr/audit-logs'].get").exists())
                .andExpect(jsonPath("$.paths['/hr/reports/{report}/export'].get.responses['200'].content['text/csv']").exists())
                .andExpect(jsonPath("$.paths['/payslips/my/{payrollId}/download'].get.responses['200']"
                        + ".content['application/pdf']").exists());
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/swagger-ui/index.html")));
        mvc.perform(options("/payslips/my/1/download").header(HttpHeaders.ORIGIN, LOCAL_ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, LOCAL_ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")));
        mvc.perform(options("/payslips/my/1/download").header(HttpHeaders.ORIGIN, "https://other.example.test")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/users/me").header(HttpHeaders.ORIGIN, LOCAL_ORIGIN)
                        .header(HttpHeaders.AUTHORIZATION, bearer(saveUser(Role.EMPLOYEE))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION));
    }

    @Test
    void existingAttendanceBlocksPendingLeaveApprovalAndKeepsTheReservedBalance() throws Exception {
        User hr = saveUser(Role.HR);
        Employee owner = saveEmployee();
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        configureAttendance(owner, hr, today);
        LeaveManage balance = new LeaveManage();
        balance.setEmployee(owner);
        balance.setLeaveType(LeaveType.CASUAL);
        balance.setLeaveYear(today.getYear());
        balance.setTotalLeaves(10);
        Long balanceId = balances.save(balance).getId();

        long requestId = id(mvc.perform(post("/leaves/apply").header("Authorization", bearer(owner.getUser()))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"leaveType":"CASUAL","startDate":"%s","endDate":"%s","reason":"Planned leave"}
                        """.formatted(today, today))));
        mvc.perform(post("/attendance/check-in").header("Authorization", bearer(owner.getUser()))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated());
        mvc.perform(patch("/hr/leaves/{id}/approve", requestId).header("Authorization", bearer(hr)))
                .andExpect(status().isConflict());
        assertThat(leaves.findById(requestId).orElseThrow().getStatus()).isEqualTo(LeaveStatus.PENDING);
        LeaveManage unchanged = balances.findById(balanceId).orElseThrow();
        assertThat(unchanged.getUsedLeaves()).isZero();
        assertThat(unchanged.getPendingLeaves()).isEqualTo(1);
        mvc.perform(get("/hr/audit-logs").param("action", "LEAVE_APPROVED").param("entityId", Long.toString(requestId))
                        .header("Authorization", bearer(hr)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void generatedAttendanceUsesApprovedLeaveAndIsIdempotent() {
        User hr = saveUser(Role.HR);
        Employee owner = saveEmployee();
        LocalDate day = LocalDate.now(BUSINESS_ZONE).minusDays(1);
        configureAttendance(owner, hr, day);
        Leave approved = new Leave();
        approved.setEmployee(owner);
        approved.setLeaveType(LeaveType.UNPAID);
        approved.setStartDate(day);
        approved.setEndDate(day);
        approved.setReason("Fixture");
        approved.setChargeableDays(1);
        approved.setStatus(LeaveStatus.APPROVED);
        Long leaveId = leaves.save(approved).getId();

        assertThat(dailyAttendance.generateAttendance(owner.getId(), day)).isEqualTo(AttendanceGenerationResult.GENERATED);
        assertThat(dailyAttendance.generateAttendance(owner.getId(), day)).isEqualTo(AttendanceGenerationResult.SKIPPED);
        Attendance recorded = attendance.findByEmployee_IdAndAttendanceDate(owner.getId(), day).orElseThrow();
        assertThat(recorded.getStatus()).isEqualTo(AttendenceStatus.ON_LEAVE);
        assertThat(recorded.getLeave().getId()).isEqualTo(leaveId);
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private long id(ResultActions created) throws Exception {
        Number id = JsonPath.read(created.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setName("Fixture");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setRole(role);
        return users.save(user);
    }

    private Employee saveEmployee() {
        Department department = new Department();
        department.setName("Final review " + UUID.randomUUID());
        Employee employee = new Employee();
        employee.setUser(saveUser(Role.EMPLOYEE));
        employee.setDepartment(departments.save(department));
        employee.setEmployeeCode(UUID.randomUUID().toString().substring(0, 12));
        employee.setDesignation("Developer");
        employee.setJoinDate(LocalDate.now(BUSINESS_ZONE).minusYears(2));
        employee.setPhoneNumber("1234567890");
        employee.setAddress("Fixture");
        return employees.save(employee);
    }

    private void configureAttendance(Employee owner, User hr, LocalDate date) {
        AttendancePolicy policy = new AttendancePolicy();
        policy.setName("Review " + UUID.randomUUID());
        policy.setLateGraceMinutes(15);
        policy.setMinimumFullDayMinutes(480);
        policy.setMinimumHalfDayMinutes(240);
        Shift shift = new Shift();
        shift.setName("Day shift " + UUID.randomUUID());
        shift.setAttendancePolicy(attendancePolicies.save(policy));
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(18, 0));
        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(owner);
        assignment.setAssignedBy(hr);
        assignment.setShift(shifts.save(shift));
        assignment.setEffectiveFrom(date);
        assignments.save(assignment);
        if (workPolicies.findByLeaveYear(date.getYear()).isEmpty()) {
            WorkPolicy workPolicy = new WorkPolicy();
            workPolicy.setLeaveYear(date.getYear());
            workPolicies.save(workPolicy);
        }
    }

    private String bearer(User user) {
        return "Bearer " + jwt.generateToken(user.getEmail());
    }
}
