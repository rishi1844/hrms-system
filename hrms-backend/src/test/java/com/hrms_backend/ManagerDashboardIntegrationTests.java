package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:hrms-manager-dashboard-${random.uuid};MODE=MySQL")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional(isolation = Isolation.REPEATABLE_READ)
class ManagerDashboardIntegrationTests {

    private static final String DASHBOARD = "/manager/dashboard";
    private static final String TEAM = "/manager/team";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private EmployeeRepo employees;
    @Autowired private DepartmentRepo departments;
    @Autowired private AttendenceRepo attendance;
    @Autowired private LeaveRepo leaves;
    @Autowired private WorkPolicyRepo workPolicies;
    @Autowired private HolidayRepo holidays;

    private LocalDate today;
    private Department department;
    private Employee manager;
    private Employee otherManager;
    private String managerToken;
    private String otherManagerToken;

    @BeforeEach
    void setupManagers() {
        today = LocalDate.now(BUSINESS_ZONE);
        Department testDepartment = new Department();
        testDepartment.setName("Team management test");
        department = departments.save(testDepartment);
        manager = saveEmployee("Manager A", Role.MANAGER, null, true);
        otherManager = saveEmployee("Manager B", Role.MANAGER, null, true);
        managerToken = bearer(manager.getUser());
        otherManagerToken = bearer(otherManager.getUser());
    }

    @Test
    void requiresManagerRoleAndHandlesEmptyTeams() throws Exception {
        mvc.perform(get(DASHBOARD)).andExpect(status().isUnauthorized());
        for (Role role : Set.of(Role.EMPLOYEE, Role.HR, Role.ADMIN)) {
            User user = saveUser(role + " account", role, true);
            mvc.perform(get(DASHBOARD).header("Authorization", bearer(user))).andExpect(status().isForbidden());
            mvc.perform(get(TEAM + "/attendance").header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden());
        }
        User noProfile = saveUser("No profile", Role.MANAGER, true);
        mvc.perform(get(DASHBOARD).header("Authorization", bearer(noProfile))).andExpect(status().isNotFound());
        mvc.perform(get(DASHBOARD).header("Authorization", managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath("$.team.totalMembers").value(0))
                .andExpect(jsonPath("$.todayAttendance.eligibleEmployees").value(0))
                .andExpect(jsonPath("$.todayAttendance.absent").value(0))
                .andExpect(jsonPath("$.employeesOnLeave").isEmpty())
                .andExpect(jsonPath("$.upcomingLeaves").isEmpty());
        mvc.perform(patch("/hr/leaves/100/approve").header("Authorization", managerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void summarizesOnlyDirectReportsAndUsesTheAttendanceCalendar() throws Exception {
        Employee present = saveEmployee("Direct present", Role.EMPLOYEE, manager, true);
        Employee onLeave = saveEmployee("Direct on leave", Role.EMPLOYEE, manager, true);
        Employee unmarked = saveEmployee("Direct unmarked", Role.EMPLOYEE, manager, true);
        Employee inactive = saveEmployee("Direct inactive", Role.EMPLOYEE, manager, false);
        Employee supervisor = saveEmployee("Direct supervisor", Role.MANAGER, manager, true);
        Employee indirect = saveEmployee("Indirect report", Role.EMPLOYEE, supervisor, true);
        Employee outsider = saveEmployee("Other team's report", Role.EMPLOYEE, otherManager, true);

        WorkPolicy policy = new WorkPolicy();
        policy.setLeaveYear(today.getYear());
        policy.setWeeklyOffDays(Set.of(today.plusDays(1).getDayOfWeek()));
        workPolicies.save(policy);
        saveAttendance(present, today, AttendenceStatus.PRESENT);
        saveAttendance(indirect, today, AttendenceStatus.ABSENT);
        saveAttendance(outsider, today, AttendenceStatus.PRESENT);
        saveAttendance(inactive, today, AttendenceStatus.ABSENT);
        saveLeave(onLeave, today, today.plusDays(1), LeaveStatus.APPROVED);
        saveLeave(indirect, today, today, LeaveStatus.APPROVED);

        Leave soon = saveLeave(unmarked, today.plusDays(1), today.plusDays(1), LeaveStatus.APPROVED);
        Leave endOfWindow = saveLeave(present, today.plusDays(30), today.plusDays(30), LeaveStatus.APPROVED);
        saveLeave(present, today.plusDays(2), today.plusDays(2), LeaveStatus.PENDING);
        saveLeave(present, today.plusDays(31), today.plusDays(31), LeaveStatus.APPROVED);
        saveLeave(inactive, today.plusDays(1), today.plusDays(1), LeaveStatus.APPROVED);
        saveLeave(outsider, today.plusDays(1), today.plusDays(1), LeaveStatus.APPROVED);

        mvc.perform(get(DASHBOARD).header("Authorization", managerToken)
                        .param("managerId", otherManager.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.team.totalMembers").value(5))
                .andExpect(jsonPath("$.team.activeMembers").value(4))
                .andExpect(jsonPath("$.team.inactiveMembers").value(1))
                .andExpect(jsonPath("$.team.reportingEmployees[*].employeeId", containsInAnyOrder(
                        id(present), id(onLeave), id(unmarked), id(inactive), id(supervisor))))
                .andExpect(jsonPath("$.team.reportingEmployees[0].phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.team.reportingEmployees[0].officialEmail").doesNotExist())
                .andExpect(jsonPath("$.todayAttendance.eligibleEmployees").value(4))
                .andExpect(jsonPath("$.todayAttendance.present").value(1))
                .andExpect(jsonPath("$.todayAttendance.absent").value(0))
                .andExpect(jsonPath("$.todayAttendance.onLeave").value(1))
                .andExpect(jsonPath("$.todayAttendance.notMarked").value(2))
                .andExpect(jsonPath("$.employeesOnLeave[*].employeeId", containsInAnyOrder(id(onLeave))))
                .andExpect(jsonPath("$.upcomingLeaves.length()").value(2))
                .andExpect(jsonPath("$.upcomingLeaves[0].id").value(soon.getId().intValue()))
                .andExpect(jsonPath("$.upcomingLeaves[1].id").value(endOfWindow.getId().intValue()));

        mvc.perform(get(TEAM + "/leaves/today").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value(id(onLeave)));
        mvc.perform(get(TEAM + "/leaves/upcoming").header("Authorization", managerToken)
                        .param("employeeId", present.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(endOfWindow.getId().intValue()));

        Holiday holiday = new Holiday();
        holiday.setName("Calendar test");
        holiday.setHolidayDate(today);
        holiday.setType(HolidayType.COMPANY);
        holiday.setDescription("Fixture");
        holidays.save(holiday);
        mvc.perform(get(DASHBOARD).header("Authorization", managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayAttendance.onLeave").value(0))
                .andExpect(jsonPath("$.todayAttendance.notMarked").value(0))
                .andExpect(jsonPath("$.employeesOnLeave").isEmpty());

        saveAttendance(onLeave, today, AttendenceStatus.ON_LEAVE);
        mvc.perform(get(DASHBOARD).header("Authorization", managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayAttendance.onLeave").value(1))
                .andExpect(jsonPath("$.employeesOnLeave[0].employeeId").value(id(onLeave)));
    }

    @Test
    void filtersAndPagesTeamHistoryWithoutRevealingOtherEmployees() throws Exception {
        Employee first = saveEmployee("First", Role.EMPLOYEE, manager, true);
        Employee second = saveEmployee("Second", Role.EMPLOYEE, manager, true);
        Employee outsider = saveEmployee("Outsider", Role.EMPLOYEE, otherManager, true);

        saveAttendance(first, today, AttendenceStatus.PRESENT);
        saveAttendance(first, today.minusDays(3), AttendenceStatus.LATE);
        saveAttendance(second, today, AttendenceStatus.LATE);
        saveAttendance(outsider, today, AttendenceStatus.LATE);
        Leave overlapping = saveLeave(first, today.minusDays(9), today.minusDays(4), LeaveStatus.APPROVED);
        saveLeave(second, today.minusDays(4), today.minusDays(4), LeaveStatus.PENDING);
        saveLeave(outsider, today.minusDays(4), today, LeaveStatus.APPROVED);

        mvc.perform(get(TEAM).header("Authorization", managerToken).param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].employeeId").value(id(second)));

        mvc.perform(get(TEAM + "/attendance").header("Authorization", managerToken)
                        .param("from", today.minusDays(3).toString()).param("status", "LATE").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].employeeId").value(id(second)))
                .andExpect(jsonPath("$.content[0].remarks").doesNotExist());

        mvc.perform(get(TEAM + "/attendance").header("Authorization", managerToken)
                        .param("employeeId", first.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("PRESENT"));

        mvc.perform(get(TEAM + "/leaves").header("Authorization", managerToken)
                        .param("employeeId", first.getId().toString()).param("status", "APPROVED")
                        .param("from", today.minusDays(5).toString()).param("to", today.minusDays(4).toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(overlapping.getId().intValue()))
                .andExpect(jsonPath("$.content[0].reason").doesNotExist())
                .andExpect(jsonPath("$.content[0].leaveType").doesNotExist());

        for (String path : Set.of("/attendance", "/leaves", "/leaves/upcoming")) {
            mvc.perform(get(TEAM + path).header("Authorization", managerToken)
                            .param("employeeId", outsider.getId().toString()))
                    .andExpect(status().isNotFound());
            mvc.perform(get(TEAM + path).header("Authorization", managerToken)
                            .param("employeeId", "9999999"))
                    .andExpect(status().isNotFound());
        }
        mvc.perform(get(TEAM + "/attendance").header("Authorization", managerToken)
                        .param("to", today.plusDays(1).toString())).andExpect(status().isBadRequest());
        mvc.perform(get(TEAM + "/leaves").header("Authorization", managerToken)
                        .param("from", today.minusDays(366).toString())).andExpect(status().isBadRequest());
        mvc.perform(get(TEAM + "/leaves").header("Authorization", managerToken)
                        .param("from", today.plusDays(1).toString())).andExpect(status().isBadRequest());
        mvc.perform(get(TEAM).header("Authorization", managerToken).param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void followsTheCurrentReportingAssignmentAfterATransfer() throws Exception {
        Employee report = saveEmployee("Transferred", Role.EMPLOYEE, manager, true);
        saveAttendance(report, today, AttendenceStatus.PRESENT);
        saveLeave(report, today, today, LeaveStatus.APPROVED);

        mvc.perform(get(TEAM + "/attendance").header("Authorization", managerToken)
                        .param("employeeId", report.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1));

        report.setManager(otherManager);
        employees.saveAndFlush(report);
        mvc.perform(get(TEAM + "/leaves").header("Authorization", managerToken)
                        .param("employeeId", report.getId().toString())).andExpect(status().isNotFound());
        mvc.perform(get(TEAM + "/attendance").header("Authorization", managerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
        mvc.perform(get(TEAM + "/attendance").header("Authorization", otherManagerToken)
                        .param("employeeId", report.getId().toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1));
    }

    private Employee saveEmployee(String name, Role role, Employee supervisor, boolean enabled) {
        Employee employee = new Employee();
        employee.setUser(saveUser(name, role, enabled));
        employee.setDepartment(department);
        employee.setManager(supervisor);
        employee.setEmployeeCode(UUID.randomUUID().toString().substring(0, 16));
        employee.setDesignation("Developer");
        employee.setJoinDate(today.minusYears(1));
        employee.setPhoneNumber("0000000000");
        employee.setAddress("Private fixture address");
        return employees.save(employee);
    }

    private User saveUser(String name, Role role, boolean enabled) {
        User user = new User();
        user.setName(name);
        user.setRole(role);
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setEnabled(enabled);
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private Integer id(Employee employee) {
        return employee.getId().intValue();
    }

    private void saveAttendance(Employee owner, LocalDate date, AttendenceStatus status) {
        Attendance record = new Attendance();
        record.setEmployee(owner);
        record.setAttendanceDate(date);
        record.setStatus(status);
        record.setRecordSource(AttendanceRecordSource.SYSTEM_GENERATED);
        record.setRemarks("Private attendance remarks");
        attendance.save(record);
    }

    private Leave saveLeave(Employee owner, LocalDate start, LocalDate end, LeaveStatus status) {
        Leave leave = new Leave();
        leave.setEmployee(owner);
        leave.setStartDate(start);
        leave.setEndDate(end);
        leave.setStatus(status);
        leave.setLeaveType(LeaveType.SICK);
        leave.setReason("Private leave reason");
        leave.setChargeableDays(1);
        leave.setAppliedAt(today.minusDays(1));
        return leaves.save(leave);
    }
}
