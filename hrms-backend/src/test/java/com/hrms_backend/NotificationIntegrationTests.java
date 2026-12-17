package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.JwtService;
import com.hrms_backend.Service.NotificationService;
import com.hrms_backend.Service.UserService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-notifications-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationIntegrationTests {

    private static final String INBOX = "/notifications/me";
    private static final String PROFILE_HR = "/hr/employee-profiles";
    private static final String REVIEW_REASON = "{\"rejectionReason\":\"Private review reason\"}";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder encoder;
    @Autowired private TransactionTemplate transactions;
    @Autowired private NotificationService notifications;
    @Autowired private UserService userService;
    @Autowired private UserRepository users;
    @Autowired private EmployeeRepo employees;
    @Autowired private DepartmentRepo departments;
    @Autowired private LeaveRepo leaves;
    @Autowired private AttendanceRegularizationRepo corrections;
    @Autowired private AttendancePolicyRepo policies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo employeeShifts;
    @Autowired private EmployeeDocumentRepo documents;
    @Autowired private HolidayRepo holidays;

    private Department department;
    private User hr;
    private String hrToken;

    @BeforeEach
    void createFixtures() {
        Department record = new Department();
        record.setName("Notifications " + UUID.randomUUID().toString().substring(0, 8));
        department = departments.save(record);
        hr = saveUser(Role.HR, ApprovalStatus.APPROVED);
        hrToken = bearer(hr);
    }

    @Test
    void accountDecisionsAreVisibleWithoutGrantingFullAccess() throws Exception {
        User approved = saveUser(Role.EMPLOYEE, ApprovalStatus.PENDING);
        User rejected = saveUser(Role.EMPLOYEE, ApprovalStatus.PENDING);
        String applicantToken = bearer(approved);
        inbox("", applicantToken).andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(patch("/hr/approval/{id}/approve", approved.getId()).header("Authorization", hrToken))
                .andExpect(status().isOk());
        mvc.perform(patch("/hr/approval/{id}/reject", rejected.getId()).header("Authorization", hrToken))
                .andExpect(status().isOk());
        record(rejected, NotificationType.PAYSLIP_AVAILABLE, 777L);

        inbox("", applicantToken).andExpect(jsonPath("$.content[0].type").value("USER_APPROVED"));
        mvc.perform(get("/hr/audit-logs?entityType=USER&actorUserId=" + hr.getId()).header("Authorization", hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", containsInAnyOrder("USER_APPROVED", "USER_REJECTED")));
        String login = postJson("/auth/login", null,
                "{\"email\":\"%s\",\"password\":\"fixture-only\"}".formatted(rejected.getEmail()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String rejectedToken = "Bearer " + JsonPath.<String>read(login, "$.jwtToken");
        ResultActions rejectedInbox = inbox("/unread", rejectedToken)
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].type").value("USER_REJECTED"));
        Number id = JsonPath.read(rejectedInbox.andReturn().getResponse().getContentAsString(), "$.content[0].id");
        mark(id.longValue(), rejectedToken).andExpect(status().isOk()).andExpect(jsonPath("$.read").value(true));
        inbox("/unread-count", rejectedToken).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get("/employees/directory").header("Authorization", rejectedToken))
                .andExpect(status().isForbidden());

        rejected.setEnabled(false);
        users.save(rejected);
        mvc.perform(get(INBOX).header("Authorization", rejectedToken)).andExpect(status().isUnauthorized());
        mvc.perform(get(INBOX)).andExpect(status().isUnauthorized());
    }

    @Test
    void listsAndMarksOnlyTheCurrentUsersNotificationsAndPreservesFirstReadTime() throws Exception {
        User owner = saveUser(Role.EMPLOYEE, ApprovalStatus.APPROVED);
        User other = saveUser(Role.EMPLOYEE, ApprovalStatus.APPROVED);
        String token = bearer(owner);
        record(owner, NotificationType.LEAVE_APPROVED, 100L);
        record(owner, NotificationType.PROFILE_UPDATE_REJECTED, 200L);
        record(other, NotificationType.DOCUMENT_VERIFIED, 300L);

        ResultActions first = inbox("/unread?size=1", token)
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].referenceId").value(200))
                .andExpect(jsonPath("$.content[0].read").value(false));
        Number ownedId = JsonPath.read(first.andReturn().getResponse().getContentAsString(), "$.content[0].id");
        String readAt = JsonPath.read(mark(ownedId.longValue(), token).andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true)).andReturn().getResponse().getContentAsString(), "$.readAt");
        assertThat(readAt).isNotBlank();
        mark(ownedId.longValue(), token).andExpect(status().isOk()).andExpect(jsonPath("$.readAt").value(readAt));
        mark(ownedId.longValue(), bearer(other)).andExpect(status().isNotFound());
        inbox("/unread-count", token).andExpect(jsonPath("$.unreadCount").value(1));
        mvc.perform(patch(INBOX + "/read-all").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.markedCount").value(1));
        mvc.perform(patch(INBOX + "/read-all").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.markedCount").value(0));
        inbox("", token).andExpect(jsonPath("$.content", hasSize(2)));
        inbox("/unread", token).andExpect(jsonPath("$.content", hasSize(0)));
        inbox("/unread-count", bearer(other)).andExpect(jsonPath("$.unreadCount").value(1));
        mvc.perform(get(INBOX + "?size=101").header("Authorization", token)).andExpect(status().isBadRequest());
    }

    @Test
    void workflowDecisionsAndFinalizedPayrollAppearInInboxAndDashboard() throws Exception {
        Employee employee = saveEmployee(LocalDate.of(2025, 1, 1), ApprovalStatus.APPROVED);
        String token = bearer(employee.getUser());
        LocalDate workDay = LocalDate.of(2026, 12, 7);
        applyDecisions("/hr/leaves", saveLeave(employee, workDay), saveLeave(employee, workDay.plusDays(1)));
        assignShift(employee);
        applyDecisions("/hr/attendance/regularizations",
                saveCorrection(employee, workDay.minusWeeks(1)), saveCorrection(employee, workDay.minusWeeks(2)));

        String change = "/employees/me/profile/change-requests";
        long nameRequest = createdId(postJson(change, token, "{\"field\":\"NAME\",\"newValue\":\"Approved Name\"}"));
        postJson(PROFILE_HR + "/change-requests/" + nameRequest + "/decision", hrToken, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isOk());
        long dobRequest = createdId(postJson(change, token, "{\"field\":\"DATE_OF_BIRTH\",\"newValue\":\"1992-12-10\"}"));
        postJson(PROFILE_HR + "/change-requests/" + dobRequest + "/decision", hrToken,
                "{\"status\":\"REJECTED\",\"reason\":\"Private review reason\"}").andExpect(status().isOk());

        String document = PROFILE_HR + "/" + employee.getId() + "/documents/";
        postJson(document + saveDocument(employee) + "/decision", hrToken, "{\"status\":\"VERIFIED\"}")
                .andExpect(status().isOk());
        postJson(document + saveDocument(employee) + "/decision", hrToken,
                "{\"status\":\"REJECTED\",\"reason\":\"Private review reason\"}").andExpect(status().isOk());

        long payrollId = createdId(postJson("/hr/payroll", hrToken, """
                {"employeeId":%d,"year":2026,"month":12,"amounts":{"baseSalary":10000}}
                """.formatted(employee.getId())));
        String payroll = "/hr/payroll/" + payrollId;
        for (String action : new String[]{"review", "approve"}) {
            mvc.perform(post(payroll + "/" + action).header("Authorization", hrToken)).andExpect(status().isOk());
        }
        inbox("/unread-count", token).andExpect(jsonPath("$.unreadCount").value(8));
        for (String action : new String[]{"finalize", "finalize", "simulate-payment"}) {
            mvc.perform(post(payroll + "/" + action).header("Authorization", hrToken)).andExpect(status().isOk());
        }

        inbox("", token)
                .andExpect(jsonPath("$.content[*].type", containsInAnyOrder("LEAVE_APPROVED", "LEAVE_REJECTED",
                        "ATTENDANCE_REGULARIZATION_APPROVED", "ATTENDANCE_REGULARIZATION_REJECTED",
                        "PROFILE_UPDATE_APPROVED", "PROFILE_UPDATE_REJECTED", "DOCUMENT_VERIFIED",
                        "DOCUMENT_REJECTED", "PAYSLIP_AVAILABLE")))
                .andExpect(content().string(not(containsString("Private review reason"))));
        mvc.perform(get("/employees/me/dashboard").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.recentNotifications", hasSize(5)))
                .andExpect(jsonPath("$.recentNotifications[0].type").value("PAYSLIP_AVAILABLE"))
                .andExpect(jsonPath("$.recentNotifications[0].referenceId").value(payrollId));
        mvc.perform(get("/hr/audit-logs?actorUserId=" + hr.getId()).header("Authorization", hrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].action", containsInAnyOrder("LEAVE_APPROVED", "LEAVE_REJECTED",
                        "ATTENDANCE_REGULARIZATION_APPROVED", "ATTENDANCE_REGULARIZATION_REJECTED",
                        "PROFILE_UPDATE_APPROVED", "PROFILE_UPDATE_REJECTED", "PAYROLL_APPROVED", "PAYROLL_FINALIZED")))
                .andExpect(content().string(not(containsString("Private review reason"))));
    }

    @Test
    void rollingBackAnApprovalAlsoRollsBackItsNotification() throws Exception {
        User user = saveUser(Role.EMPLOYEE, ApprovalStatus.PENDING);
        transactions.executeWithoutResult(transaction -> {
            userService.updateApprovalStatus(user.getId(), ApprovalStatus.APPROVED, hr.getEmail());
            transaction.setRollbackOnly();
        });

        assertThat(users.findById(user.getId()).orElseThrow().getApprovalStatus()).isEqualTo(ApprovalStatus.PENDING);
        inbox("/unread-count", bearer(user)).andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(get("/hr/audit-logs?entityType=USER&entityId=" + user.getId()).header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    @Test
    void concurrentHolidaySweepsSendOnceAndRespectEligibilityAndDateWindow() throws Exception {
        LocalDate today = LocalDate.of(2010, 4, 1);
        Employee recipient = saveEmployee(today.minusYears(1), ApprovalStatus.APPROVED);
        Employee inactive = saveEmployee(today.minusYears(1), ApprovalStatus.APPROVED);
        inactive.getUser().setEnabled(false);
        users.save(inactive.getUser());
        Employee leaving = saveEmployee(today.minusYears(1), ApprovalStatus.APPROVED);
        leaving.setLastWorkingDate(today.plusDays(1));
        employees.save(leaving);
        Employee unapproved = saveEmployee(today.minusYears(1), ApprovalStatus.PENDING);
        Employee future = saveEmployee(today.plusDays(4), ApprovalStatus.APPROVED);
        saveHoliday(today.minusDays(1), HolidayType.NATIONAL, "Past Holiday");
        saveHoliday(today.plusDays(2), HolidayType.NATIONAL, "Company Holiday");
        saveHoliday(today.plusDays(3), HolidayType.OPTIONAL, "Choice Holiday");
        saveHoliday(today.plusDays(4), HolidayType.NATIONAL, "Later Holiday");

        CyclicBarrier start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return notifications.sendUpcomingHolidayReminders(today);
            });
            var second = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return notifications.sendUpcomingHolidayReminders(today);
            });
            assertThat(new int[]{first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(0, 2);
        }
        assertThat(notifications.sendUpcomingHolidayReminders(today)).isZero();
        inbox("", bearer(recipient.getUser())).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[*].type", containsInAnyOrder("UPCOMING_HOLIDAY", "UPCOMING_HOLIDAY")))
                .andExpect(jsonPath("$.content[*].message", containsInAnyOrder(
                        "Company Holiday is on 2010-04-03.", "Choice Holiday is on 2010-04-04 (optional holiday).")));
        inbox("/unread-count", bearer(leaving.getUser())).andExpect(jsonPath("$.unreadCount").value(0));
        inbox("/unread-count", bearer(future.getUser())).andExpect(jsonPath("$.unreadCount").value(0));
        assertThat(notifications.countUnread(inactive.getUser().getEmail())).isZero();
        transactions.executeWithoutResult(transaction -> {
            User accepted = users.findById(unapproved.getUser().getId()).orElseThrow();
            accepted.setApprovalStatus(ApprovalStatus.APPROVED);
        });
        inbox("/unread-count", bearer(unapproved.getUser())).andExpect(jsonPath("$.unreadCount").value(0));
    }

    private ResultActions inbox(String path, String token) throws Exception {
        return mvc.perform(get(INBOX + path).header("Authorization", token)).andExpect(status().isOk());
    }

    private ResultActions mark(long id, String token) throws Exception {
        return mvc.perform(patch(INBOX + "/{id}/read", id).header("Authorization", token));
    }

    private ResultActions postJson(String path, String token, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (token != null) {
            request.header("Authorization", token);
        }
        return mvc.perform(request);
    }

    private long createdId(ResultActions response) throws Exception {
        Number id = JsonPath.read(response.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }

    private void record(User owner, NotificationType type, long referenceId) {
        transactions.executeWithoutResult(transaction -> notifications.record(owner, type, referenceId));
    }

    private void applyDecisions(String base, long approved, long rejected) throws Exception {
        mvc.perform(patch(base + "/{id}/approve", approved).header("Authorization", hrToken))
                .andExpect(status().isOk());
        mvc.perform(patch(base + "/{id}/reject", rejected).header("Authorization", hrToken)
                        .contentType(MediaType.APPLICATION_JSON).content(REVIEW_REASON))
                .andExpect(status().isOk());
    }

    private long saveLeave(Employee employee, LocalDate day) {
        Leave leave = new Leave();
        leave.setEmployee(employee);
        leave.setLeaveType(LeaveType.UNPAID);
        leave.setStartDate(day);
        leave.setEndDate(day);
        leave.setChargeableDays(1);
        leave.setReason("Leave request");
        leave.setAppliedAt(day.minusDays(3));
        return leaves.save(leave).getId();
    }

    private void assignShift(Employee employee) {
        AttendancePolicy policy = new AttendancePolicy();
        policy.setName("Day policy");
        policy.setLateGraceMinutes(10);
        policy.setMinimumFullDayMinutes(480);
        policy.setMinimumHalfDayMinutes(240);
        Shift shift = new Shift();
        shift.setName("Day shift");
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(18, 0));
        shift.setAttendancePolicy(policies.save(policy));
        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(employee);
        assignment.setShift(shifts.save(shift));
        assignment.setEffectiveFrom(employee.getJoinDate());
        assignment.setAssignedBy(hr);
        employeeShifts.save(assignment);
    }

    private long saveCorrection(Employee employee, LocalDate day) {
        AttendanceRegularization request = new AttendanceRegularization();
        request.setEmployee(employee);
        request.setAttendanceDate(day);
        request.setRegularizationType(RegularizationType.MISSING_ATTENDANCE);
        request.setReqCheckIn(day.atTime(9, 0));
        request.setReqCheckOut(day.atTime(18, 0));
        request.setReason("Missing original record");
        return corrections.save(request).getId();
    }

    private long saveDocument(Employee employee) {
        EmployeeDocument document = new EmployeeDocument();
        document.setEmployee(employee);
        document.setType(EmployeeDocument.Type.OTHER);
        document.setFileName("fixture.pdf");
        document.setContentType("application/pdf");
        document.setSizeBytes(10);
        document.setStorageKey(UUID.randomUUID().toString());
        document.setUploadedAt(LocalDateTime.now());
        return documents.save(document).getId();
    }

    private void saveHoliday(LocalDate day, HolidayType type, String name) {
        Holiday holiday = new Holiday();
        holiday.setName(name);
        holiday.setDescription("Fixture holiday");
        holiday.setType(type);
        holiday.setHolidayDate(day);
        holidays.save(holiday);
    }

    private Employee saveEmployee(LocalDate joined, ApprovalStatus approval) {
        Employee employee = new Employee();
        employee.setUser(saveUser(Role.EMPLOYEE, approval));
        employee.setDepartment(department);
        employee.setEmployeeCode(UUID.randomUUID().toString().substring(0, 12));
        employee.setDesignation("Software Engineer");
        employee.setJoinDate(joined);
        employee.setPhoneNumber("0000000000");
        employee.setAddress("Fixture address");
        return employees.save(employee);
    }

    private User saveUser(Role role, ApprovalStatus approval) {
        User user = new User();
        user.setName("Example User");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash(encoder.encode("fixture-only"));
        user.setRole(role);
        user.setApprovalStatus(approval);
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
