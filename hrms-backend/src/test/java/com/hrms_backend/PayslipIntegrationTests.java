package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.DepartmentRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.PayrollRepo;
import com.hrms_backend.Repository.UserRepository;
import com.hrms_backend.Service.JwtService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:hrms-payslips-${random.uuid};MODE=MySQL",
        "hrms.payslip.company-name=Northstar Demo"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PayslipIntegrationTests {

    private static final String MY = "/payslips/my";
    private static final String HR = "/hr/payslips";
    private static final YearMonth PERIOD = YearMonth.of(2026, 12);

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private DepartmentRepo departments;
    @Autowired private EmployeeRepo employees;
    @Autowired private PayrollRepo payroll;

    private Employee employee;
    private Employee other;
    private String employeeToken;
    private String otherToken;
    private String hrToken;

    @BeforeEach
    void createFixtures() {
        Department department = saveDepartment("Engineering");
        employee = saveEmployee("Riya Sharma", department);
        other = saveEmployee("Other Employee", department);
        employeeToken = bearer(employee.getUser());
        otherToken = bearer(other.getUser());
        hrToken = bearer(saveUser("HR Operator", Role.HR));
    }

    @Test
    void listsOnlyOwnFinalizedPayslipsAndEnforcesDownloadAccess() throws Exception {
        PayrollRecord latest = savePayroll(employee, PERIOD, PayrollStatus.FINALIZED);
        savePayroll(employee, PERIOD.minusMonths(1), PayrollStatus.FINALIZED);
        PayrollRecord draft = savePayroll(employee, PERIOD.plusMonths(1), PayrollStatus.CALCULATED);
        PayrollRecord foreign = savePayroll(other, PERIOD, PayrollStatus.FINALIZED);
        String managerToken = bearer(saveUser("Manager", Role.MANAGER));
        String adminToken = bearer(saveUser("Admin", Role.ADMIN));

        mvc.perform(get(MY + "?size=1").header("Authorization", employeeToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].payrollId").value(latest.getId().intValue()))
                .andExpect(jsonPath("$.content[0].netPayable").value(51000))
                .andExpect(jsonPath("$.content[0].paymentStatus").value("UNPAID"))
                .andExpect(jsonPath("$.content[0].downloadUrl").value(MY + "/" + latest.getId() + "/download"));
        mvc.perform(get(MY + "?size=101").header("Authorization", employeeToken))
                .andExpect(status().isBadRequest());
        mvc.perform(get(MY + "/" + latest.getId() + "/download")).andExpect(status().isUnauthorized());

        requestPdf(MY, foreign.getId(), employeeToken).andExpect(status().isNotFound());
        requestPdf(MY, latest.getId(), otherToken).andExpect(status().isNotFound());
        requestPdf(MY, draft.getId(), employeeToken).andExpect(status().isNotFound());
        requestPdf(HR, draft.getId(), hrToken).andExpect(status().isNotFound());
        requestPdf(HR, latest.getId(), employeeToken).andExpect(status().isForbidden());
        requestPdf(HR, latest.getId(), managerToken).andExpect(status().isForbidden());
        requestPdf(HR, latest.getId(), adminToken).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
    }

    @Test
    void downloadsFinalizedSnapshotAndLabelsSimulatedPayment() throws Exception {
        long payrollId = createThroughWorkflow();
        String previousCode = employee.getEmployeeCode();
        PayrollEmployeeSnapshot captured = payroll.findById(payrollId).orElseThrow().getEmployeeSnapshot();
        assertThat(captured.name()).isEqualTo("Riya Sharma");
        assertThat(captured.departmentName()).isEqualTo(employee.getDepartment().getName());

        User renamed = users.findById(employee.getUser().getId()).orElseThrow();
        renamed.setName("Renamed Employee");
        users.save(renamed);
        Employee transferred = employees.findById(employee.getId()).orElseThrow();
        transferred.setEmployeeCode("NEW-WORK-CODE");
        transferred.setDepartment(saveDepartment("Operations"));
        transferred.setDesignation("Team Lead");
        employees.save(transferred);

        String employeePdf = readPdf(requestPdf(MY, payrollId, employeeToken)
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(header().string("Content-Disposition",
                        "attachment; filename=\"payslip-2026-12-" + payrollId + ".pdf\"")));
        assertThat(employeePdf).contains("Northstar Demo", "Payslip", "December 2026", "Riya Sharma", previousCode,
                        employee.getDepartment().getName(), "Software Engineer", "Base salary", "Additional earnings",
                        "Gross earnings", "Deductions", "Net payable salary", "INR 50,000.00", "INR 2,500.00",
                        "INR 52,500.00", "INR 1,500.00", "INR 51,000.00", "Unpaid")
                .doesNotContain("Renamed Employee", "NEW-WORK-CODE", "Team Lead", "current profile");

        action(payrollId, "simulate-payment").andExpect(status().isOk());
        String hrPdf = readPdf(requestPdf(HR, payrollId, hrToken).andExpect(status().isOk()));
        assertThat(hrPdf).contains("Riya Sharma", "Simulated payment recorded", "No funds were transferred.",
                        "INR 51,000.00")
                .doesNotContain("Unpaid");
        mvc.perform(get(MY).header("Authorization", employeeToken)).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].paymentStatus").value("SIMULATED_PAID"));
    }

    @Test
    void keepsLegacyFinalizedRecordsDownloadableWithoutWritingAPayslip() throws Exception {
        PayrollRecord legacy = savePayroll(employee, PERIOD.minusMonths(3), PayrollStatus.FINALIZED);
        String pdf = readPdf(requestPdf(MY, legacy.getId(), employeeToken).andExpect(status().isOk()));

        assertThat(pdf).contains("September 2026", "Riya Sharma", "INR 51,000.00",
                "Employee details reflect the current profile for this historical payroll.");
        assertThat(payroll.findById(legacy.getId()).orElseThrow().getEmployeeSnapshot()).isNull();
    }

    private long createThroughWorkflow() throws Exception {
        String request = """
                {"employeeId":%d,"year":2026,"month":12,
                 "amounts":{"baseSalary":50000,"additionalEarnings":2500,"deductions":1500}}
                """.formatted(employee.getId());
        String body = mvc.perform(post("/hr/payroll").header("Authorization", hrToken)
                        .contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        Number id = com.jayway.jsonpath.JsonPath.read(body, "$.id");
        long payrollId = id.longValue();
        action(payrollId, "review").andExpect(status().isOk());
        action(payrollId, "approve").andExpect(status().isOk());
        action(payrollId, "finalize").andExpect(status().isOk());
        return payrollId;
    }

    private ResultActions action(long id, String action) throws Exception {
        return mvc.perform(post("/hr/payroll/" + id + "/" + action).header("Authorization", hrToken));
    }

    private ResultActions requestPdf(String root, Long id, String token) throws Exception {
        return mvc.perform(get(root + "/" + id + "/download").header("Authorization", token));
    }

    private String readPdf(ResultActions result) throws Exception {
        try (var pdf = Loader.loadPDF(result.andReturn().getResponse().getContentAsByteArray())) {
            assertThat(pdf.getNumberOfPages()).isEqualTo(1);
            return new PDFTextStripper().getText(pdf);
        }
    }

    private Employee saveEmployee(String name, Department department) {
        Employee record = new Employee();
        record.setUser(saveUser(name, Role.EMPLOYEE));
        record.setDepartment(department);
        record.setEmployeeCode(UUID.randomUUID().toString().substring(0, 12));
        record.setDesignation("Software Engineer");
        record.setJoinDate(LocalDate.of(2025, 1, 1));
        record.setPhoneNumber("0000000000");
        record.setAddress("Fixture address");
        return employees.save(record);
    }

    private Department saveDepartment(String name) {
        Department department = new Department();
        department.setName(name + " " + UUID.randomUUID().toString().substring(0, 8));
        return departments.save(department);
    }

    private User saveUser(String name, Role role) {
        User user = new User();
        user.setName(name);
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        user.setRole(role);
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }

    private PayrollRecord savePayroll(Employee owner, YearMonth month, PayrollStatus status) {
        LocalDateTime now = LocalDateTime.now();
        PayrollRecord record = new PayrollRecord(owner, month.atDay(1), "INR", now);
        record.setAmounts(new BigDecimal("50000"), new BigDecimal("2500"), new BigDecimal("1500"),
                new BigDecimal("52500"), new BigDecimal("51000"));
        record.setStatus(status);
        if (status == PayrollStatus.FINALIZED) {
            record.setFinalizedAt(now);
        }
        return payroll.save(record);
    }
}
