package com.hrms_backend;

import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.Department;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.Role;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Repository.DepartmentRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.UserRepository;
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
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PayrollIntegrationTests {

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository userRepo;
    @Autowired private DepartmentRepo departmentRepo;
    @Autowired private EmployeeRepo employeeRepo;
    @Autowired private JwtService jwtService;

    private Employee employee;
    private Department department;
    private String hrToken;
    private String employeeToken;

    @BeforeEach
    void createTestEmployees() {
        department = new Department();
        department.setName("Payroll test " + UUID.randomUUID());
        department = departmentRepo.save(department);
        employee = createEmployee(LocalDate.of(2026, 1, 1), Role.EMPLOYEE);
        employeeToken = bearer(employee.getUser());
        hrToken = bearer(saveUser(Role.HR));
    }

    @Test
    void processesAndSimulatesFinalizedPayrollWithAnIdempotentReference() throws Exception {
        submit("/hr/payroll/preview", hrToken, request(employee, 12, "125.13"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("INR"))
                .andExpect(jsonPath("$.grossEarnings").value(10250.78))
                .andExpect(jsonPath("$.netPayable").value(10125.65));
        mvc.perform(get("/hr/payroll?year=2026&month=12").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content").isEmpty());

        String location = createPayroll(employee, 12);
        action(location, "simulate-payment").andExpect(status().isConflict());
        action(location, "approve").andExpect(status().isConflict());
        action(location, "review").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVIEWED"));
        action(location, "approve").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"));
        action(location, "finalize").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FINALIZED"))
                .andExpect(jsonPath("$.paymentStatus").value("UNPAID"));

        mvc.perform(put(location + "/amounts").header("Authorization", hrToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"baseSalary\":9000}"))
                .andExpect(status().isConflict());

        String reference = "SIM-PAYROLL-" + location.substring(location.lastIndexOf('/') + 1);
        String first = action(location, "simulate-payment").andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("SIMULATED_PAID"))
                .andExpect(jsonPath("$.paymentReference").value(reference))
                .andExpect(jsonPath("$.simulatedAt").exists())
                .andExpect(jsonPath("$.amounts.netPayable").value(10125.65))
                .andReturn().getResponse().getContentAsString();
        String retry = action(location, "simulate-payment").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(retry).isEqualTo(first);
    }

    @Test
    void enforcesRolesAndShowsOnlyThePrincipalsFinalizedPayroll() throws Exception {
        String adminToken = bearer(saveUser(Role.ADMIN));
        String managerToken = bearer(createEmployee(LocalDate.of(2026, 1, 1), Role.MANAGER).getUser());
        Employee other = createEmployee(LocalDate.of(2026, 1, 1), Role.EMPLOYEE);
        String ownFinal = createPayroll(employee, 10);
        String ownUnfinalized = createPayroll(employee, 9);
        String otherFinal = createPayroll(other, 10);
        finalizeRecord(ownFinal);
        finalizeRecord(otherFinal);

        mvc.perform(get(ownFinal)).andExpect(status().isUnauthorized());
        mvc.perform(get(otherFinal).header("Authorization", employeeToken)).andExpect(status().isForbidden());
        submit("/hr/payroll/preview", managerToken, request(employee, 11, "0"))
                .andExpect(status().isForbidden());
        mvc.perform(get(ownUnfinalized).header("Authorization", adminToken)).andExpect(status().isOk());
        mvc.perform(get("/payroll/my").header("Authorization", employeeToken)
                        .param("employeeId", other.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeId").value(employee.getId().intValue()))
                .andExpect(jsonPath("$.content[0].month").value(10));
    }

    @Test
    void rejectsInvalidAmountsAndPeriodsAndRequiresReviewAfterEdits() throws Exception {
        submit("/hr/payroll", hrToken, request(employee, 13, "0")).andExpect(status().isBadRequest());
        submit("/hr/payroll", hrToken, request(employee, 11, "1.001")).andExpect(status().isBadRequest());
        submit("/hr/payroll", hrToken, request(employee, 11, "25000")).andExpect(status().isBadRequest());
        submit("/hr/payroll", hrToken, request(employee, 11, "-1")).andExpect(status().isBadRequest());
        submit("/hr/payroll", hrToken, "{").andExpect(status().isBadRequest());
        Employee laterJoiner = createEmployee(LocalDate.of(2027, 1, 1), Role.EMPLOYEE);
        submit("/hr/payroll", hrToken, request(laterJoiner, 11, "0")).andExpect(status().isBadRequest());

        String location = createPayroll(employee, 11);
        action(location, "review").andExpect(status().isOk());
        action(location, "approve").andExpect(status().isOk());
        mvc.perform(put(location + "/amounts").header("Authorization", hrToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"baseSalary\":9000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CALCULATED"))
                .andExpect(jsonPath("$.amounts.netPayable").value(9000.00));
        action(location, "finalize").andExpect(status().isConflict());
    }

    @Test
    void allowsOnlyOneMonthlyRecordWhenCreateRequestsRace() throws Exception {
        var ready = new CyclicBarrier(2);
        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> submitConcurrently(ready));
            var second = workers.submit(() -> submitConcurrently(ready));
            assertThat(new int[]{first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(201, 409);
        }
    }

    private int submitConcurrently(CyclicBarrier ready) throws Exception {
        ready.await(5, TimeUnit.SECONDS);
        return submit("/hr/payroll", hrToken, request(employee, 8, "0"))
                .andReturn().getResponse().getStatus();
    }

    private void finalizeRecord(String location) throws Exception {
        action(location, "review").andExpect(status().isOk());
        action(location, "approve").andExpect(status().isOk());
        action(location, "finalize").andExpect(status().isOk());
    }

    private String createPayroll(Employee owner, int month) throws Exception {
        return submit("/hr/payroll", hrToken, request(owner, month, "125.13"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("CALCULATED"))
                .andReturn().getResponse().getHeader("Location");
    }

    private String request(Employee owner, int month, String deductions) {
        return """
                {"employeeId":%d,"year":2026,"month":%d,
                 "amounts":{"baseSalary":10000.25,"additionalEarnings":250.53,"deductions":%s}}
                """.formatted(owner.getId(), month, deductions);
    }

    private ResultActions submit(String url, String token, String body) throws Exception {
        return mvc.perform(post(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions action(String location, String action) throws Exception {
        return mvc.perform(post(location + "/" + action).header("Authorization", hrToken));
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private Employee createEmployee(LocalDate joinDate, Role role) {
        Employee result = new Employee();
        result.setUser(saveUser(role));
        result.setDepartment(department);
        result.setEmployeeCode(UUID.randomUUID().toString().substring(0, 16));
        result.setDesignation("Test employee");
        result.setJoinDate(joinDate);
        result.setAddress("Test address");
        result.setPhoneNumber("0000000000");
        return employeeRepo.save(result);
    }

    private User saveUser(Role role) {
        User user = new User();
        user.setName("Payroll Test User");
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setRole(role);
        return userRepo.save(user);
    }
}
