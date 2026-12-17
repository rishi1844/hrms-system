package com.hrms_backend;

import com.hrms_backend.Entity.*;
import com.hrms_backend.Repository.*;
import com.hrms_backend.Service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmployeeProfileIntegrationTests {

    private static final String ME = "/employees/me";
    private static final String HR = "/hr/employee-profiles";
    private static final String PERSONAL = """
            {"phoneNumber":"9876543210","personalEmail":"private@example.test","gender":"Woman",
             "currentAddress":"New current address","permanentAddress":"Permanent address"}
            """;
    private static final String CONTACT = """
            {"name":"Example Contact","relationship":"Sibling","phoneNumber":"+919876543210"}
            """;
    private static final byte[] PDF = "%PDF-1.4\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    static Path files;

    @DynamicPropertySource
    static void storagePath(DynamicPropertyRegistry settings) {
        settings.add("hrms.profile.storage-dir", () -> files.resolve("private").toString());
    }

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private EmployeeRepo employees;
    @Autowired private DepartmentRepo departments;
    @Autowired private AttendancePolicyRepo policies;
    @Autowired private ShiftRepo shifts;
    @Autowired private EmployeeShiftRepo shiftAssignments;
    @Autowired private EmployeeBankDetailsRepo bankRepo;
    @Autowired private JwtService jwtService;

    private Department department;
    private Employee employee;
    private Employee other;
    private User hr;
    private String ownerToken;
    private String otherToken;
    private String hrToken;

    @BeforeEach
    void setUp() {
        Department fixture = new Department();
        fixture.setName("Profile test " + UUID.randomUUID());
        department = departments.save(fixture);
        other = employee("Example Manager", "Team Lead", Role.MANAGER, null, true);
        employee = employee("Example Employee", "Developer", Role.EMPLOYEE, other, true);
        ownerToken = bearer(employee.getUser());
        otherToken = bearer(other.getUser());
        hr = user("Example HR", Role.HR, true);
        hrToken = bearer(hr);
    }

    @Test
    void combinesExistingProfileAndShiftAndRestrictsPersonalEdits() throws Exception {
        assignShift();
        mvc.perform(get(ME + "/profile")).andExpect(status().isUnauthorized());
        mvc.perform(get(ME + "/profile").header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAddress").value("Original address"))
                .andExpect(jsonPath("$.officialEmail").value(employee.getUser().getEmail()))
                .andExpect(jsonPath("$.reportingManager.name").value("Example Manager"))
                .andExpect(jsonPath("$.assignedShift.name").value("Example Morning Shift"));

        putJson(ME + "/profile/personal", ownerToken, PERSONAL.strip().replace("}", """
                , "role":"ADMIN", "name":"Attacker", "designation":"Director", "departmentId":999,
                "employmentStatus":"INACTIVE", "reportingManager":null, "dateOfBirth":"1999-01-01"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentAddress").value("New current address"))
                .andExpect(jsonPath("$.personalEmail").value("private@example.test"))
                .andExpect(jsonPath("$.name").value("Example Employee"))
                .andExpect(jsonPath("$.designation").value("Developer"))
                .andExpect(jsonPath("$.employmentStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.dateOfBirth").isEmpty());
        mvc.perform(get(HR + "/" + employee.getId()).header("Authorization", ownerToken))
                .andExpect(status().isForbidden());
        assertThat(users.findById(employee.getUser().getId()).orElseThrow().getRole()).isEqualTo(Role.EMPLOYEE);
    }

    @Test
    void approvesAndRejectsProfileChangesAndProtectsAgainstStaleApproval() throws Exception {
        long nameRequest = id(postJson(ME + "/profile/change-requests", ownerToken,
                "{\"field\":\"NAME\",\"newValue\":\"Updated Employee\"}").andExpect(status().isCreated()));
        postJson(ME + "/profile/change-requests", ownerToken, "{\"field\":\"NAME\",\"newValue\":\"Duplicate\"}")
                .andExpect(status().isConflict());
        mvc.perform(get(ME + "/profile/change-requests").header("Authorization", otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
        postJson(HR + "/change-requests/" + nameRequest + "/decision", ownerToken, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isForbidden());
        postJson(HR + "/change-requests/" + nameRequest + "/decision", hrToken, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.decidedBy").value(hr.getId().intValue()));
        mvc.perform(get(ME + "/profile").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated Employee"));

        long dobRequest = id(postJson(ME + "/profile/change-requests", ownerToken,
                "{\"field\":\"DATE_OF_BIRTH\",\"newValue\":\"1998-05-01\"}").andExpect(status().isCreated()));
        long stale = id(postJson(ME + "/profile/change-requests", ownerToken,
                "{\"field\":\"NAME\",\"newValue\":\"Stale name\"}").andExpect(status().isCreated()));
        putJson(HR + "/" + employee.getId(), hrToken, """
                {"name":"HR corrected name","dateOfBirth":"1998-04-01","personal":%s}
                """.formatted(PERSONAL)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("HR corrected name"));
        postJson(HR + "/change-requests/" + stale + "/decision", hrToken, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isConflict());
        postJson(HR + "/change-requests/" + dobRequest + "/decision", hrToken, "{\"status\":\"REJECTED\"}")
                .andExpect(status().isBadRequest());
        postJson(HR + "/change-requests/" + dobRequest + "/decision", hrToken,
                "{\"status\":\"REJECTED\",\"reason\":\"Verified date already entered\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.rejectionReason").value("Verified date already entered"));

        long newDob = id(postJson(ME + "/profile/change-requests", ownerToken,
                "{\"field\":\"DATE_OF_BIRTH\",\"newValue\":\"1998-04-02\"}").andExpect(status().isCreated()));
        postJson(HR + "/change-requests/" + newDob + "/decision", hrToken, "{\"status\":\"APPROVED\"}")
                .andExpect(status().isOk());
        mvc.perform(get(ME + "/profile").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.dateOfBirth").value("1998-04-02"));
    }

    @Test
    void maintainsPrimaryContactsAndEnforcesOwnership() throws Exception {
        String url = ME + "/emergency-contacts";
        long first = id(postJson(url, ownerToken, CONTACT).andExpect(status().isCreated())
                .andExpect(jsonPath("$.primary").value(true)));
        long second = id(postJson(url, ownerToken, CONTACT.replace("Example Contact", "Second Contact"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.primary").value(false)));
        putJson(url + "/" + first, otherToken, CONTACT).andExpect(status().isNotFound());
        putJson(url + "/" + second, ownerToken, CONTACT.replace("Example Contact", "Updated Contact"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated Contact"));
        mvc.perform(put(url + "/" + second + "/primary").header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.primary").value(true));
        mvc.perform(get(url).header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].primary").value(false));
        mvc.perform(delete(url + "/" + second).header("Authorization", ownerToken))
                .andExpect(status().isNoContent());
        mvc.perform(get(url).header("Authorization", ownerToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].primary").value(true))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void serializesConcurrentFirstContactCreation() throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> addContactTogether(start));
            var second = pool.submit(() -> addContactTogether(start));
            assertThat(new Boolean[]{first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder(true, false);
        }
    }

    @Test
    void appliesOnlyOneDecisionWhenReviewersRace() throws Exception {
        long id = id(postJson(ME + "/profile/change-requests", ownerToken,
                "{\"field\":\"NAME\",\"newValue\":\"Reviewed name\"}").andExpect(status().isCreated()));
        String route = HR + "/change-requests/" + id + "/decision";
        String adminToken = bearer(user("Example Admin", Role.ADMIN, true));
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var approval = pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return postJson(route, hrToken, "{\"status\":\"APPROVED\"}").andReturn().getResponse().getStatus();
            });
            var rejection = pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                return postJson(route, adminToken, "{\"status\":\"REJECTED\",\"reason\":\"Needs confirmation\"}")
                        .andReturn().getResponse().getStatus();
            });
            int approved = approval.get(15, TimeUnit.SECONDS);
            assertThat(new int[]{approved, rejection.get(15, TimeUnit.SECONDS)}).containsExactlyInAnyOrder(200, 409);
            mvc.perform(get(ME + "/profile").header("Authorization", ownerToken)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(approved == 200 ? "Reviewed name" : "Example Employee"));
        }
    }

    @Test
    void keepsOnlyMaskedDummyBankDetailsAndSupportsUpdates() throws Exception {
        String bank = """
                {"accountHolderName":"Example Employee","bankName":"Demo Bank",
                 "accountNumber":"123456789012","ifscCode":"demo0000001"}
                """;
        putJson(ME + "/bank-details", ownerToken, bank)
                .andExpect(status().isOk()).andExpect(jsonPath("$.maskedAccountNumber").value("****9012"))
                .andExpect(jsonPath("$.ifscCode").value("DEMO0000001"))
                .andExpect(content().string(not(containsString("123456789012"))));
        assertThat(bankRepo.findById(employee.getId()).orElseThrow().getAccountLastFour()).isEqualTo("9012");
        mvc.perform(get(ME + "/bank-details").header("Authorization", otherToken))
                .andExpect(status().isNotFound());
        putJson(HR + "/" + employee.getId() + "/bank-details", hrToken, bank.replace("123456789012", "812345678999"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.maskedAccountNumber").value("****8999"));
    }

    @Test
    void validatesDocumentUploadsAndEnforcesReviewAndDownloadRules() throws Exception {
        uploadDocument("fake.pdf", "not a pdf".getBytes(StandardCharsets.UTF_8)).andExpect(status().isBadRequest());
        uploadDocument("resume.pdf", new byte[5 * 1024 * 1024 + 1]).andExpect(status().isBadRequest());
        long id = id(uploadDocument("../resume.pdf", PDF).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING")).andExpect(jsonPath("$.fileName").value("resume.pdf"))
                .andExpect(jsonPath("$.storageKey").doesNotExist()));
        String owned = ME + "/documents/" + id;
        String managed = HR + "/" + employee.getId() + "/documents/" + id;
        mvc.perform(get(owned + "/download").header("Authorization", otherToken))
                .andExpect(status().isNotFound());
        mvc.perform(get(managed + "/download").header("Authorization", hrToken))
                .andExpect(status().isOk()).andExpect(content().bytes(PDF))
                .andExpect(header().string("Content-Disposition", containsString("attachment")));
        postJson(managed + "/decision", hrToken, "{\"status\":\"VERIFIED\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("VERIFIED"));
        mvc.perform(delete(owned).header("Authorization", ownerToken)).andExpect(status().isConflict());

        long rejected = id(uploadDocument("other.pdf", PDF).andExpect(status().isCreated()));
        String review = HR + "/" + employee.getId() + "/documents/" + rejected + "/decision";
        postJson(review, hrToken, "{\"status\":\"REJECTED\"}").andExpect(status().isBadRequest());
        postJson(review, hrToken, "{\"status\":\"REJECTED\",\"reason\":\"Upload a readable copy\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.rejectionReason").value("Upload a readable copy"));
        long beforeDelete = countFiles();
        mvc.perform(delete(ME + "/documents/" + rejected).header("Authorization", ownerToken))
                .andExpect(status().isNoContent());
        assertThat(countFiles()).isEqualTo(beforeDelete - 1);
    }

    @Test
    void servesProtectedPhotosAndReplacesTheOldFile() throws Exception {
        byte[] first = png(0xff8800);
        byte[] second = png(0x0099ff);
        String url = ME + "/profile/photo";
        uploadPhoto(url, first).andExpect(status().isOk()).andExpect(jsonPath("$.photoUrl").value(url));
        long beforeReplacement = countFiles();
        uploadPhoto(url, second).andExpect(status().isOk());
        assertThat(countFiles()).isEqualTo(beforeReplacement);
        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).header("Authorization", otherToken)).andExpect(status().isNotFound());
        mvc.perform(get(url).header("Authorization", ownerToken)).andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG)).andExpect(content().bytes(second))
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }

    @Test
    void filtersDirectoryWithoutExposingPrivateFields() throws Exception {
        Employee inactive = employee("Inactive Developer", "Developer", Role.EMPLOYEE, null, false);
        putJson(ME + "/profile/personal", ownerToken, PERSONAL).andExpect(status().isOk());
        mvc.perform(get("/employees/directory").header("Authorization", otherToken)
                        .param("search", "example employee").param("departmentId", department.getId().toString())
                        .param("designation", "developer").param("status", "ACTIVE").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeCode").value(employee.getEmployeeCode()))
                .andExpect(jsonPath("$.content[0].personalEmail").doesNotExist())
                .andExpect(jsonPath("$.content[0].officialEmail").doesNotExist())
                .andExpect(jsonPath("$.content[0].phoneNumber").doesNotExist())
                .andExpect(jsonPath("$.content[0].currentAddress").doesNotExist());
        mvc.perform(get("/employees/directory").header("Authorization", ownerToken)
                        .param("search", inactive.getEmployeeCode().toLowerCase()).param("status", "INACTIVE"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Inactive Developer"));
        mvc.perform(get("/employees/directory").header("Authorization", ownerToken).param("search", "%"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.totalElements").value(0));
    }

    private boolean addContactTogether(CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        var result = postJson(ME + "/emergency-contacts", ownerToken, CONTACT).andExpect(status().isCreated());
        return com.jayway.jsonpath.JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.primary");
    }

    private ResultActions uploadDocument(String name, byte[] content) throws Exception {
        return mvc.perform(multipart(ME + "/documents")
                .file(new MockMultipartFile("file", name, "application/pdf", content))
                .param("type", "RESUME").header("Authorization", ownerToken));
    }

    private ResultActions uploadPhoto(String url, byte[] content) throws Exception {
        return mvc.perform(multipart(HttpMethod.PUT, url)
                .file(new MockMultipartFile("file", "photo.png", "image/png", content))
                .header("Authorization", ownerToken));
    }

    private byte[] png(int color) throws Exception {
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, color);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    private long countFiles() throws Exception {
        try (var contents = Files.list(files.resolve("private"))) {
            return contents.count();
        }
    }

    private long id(ResultActions result) throws Exception {
        Number value = com.jayway.jsonpath.JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id");
        return value.longValue();
    }

    private ResultActions putJson(String url, String token, String json) throws Exception {
        return mvc.perform(put(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions postJson(String url, String token, String json) throws Exception {
        return mvc.perform(post(url).header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private void assignShift() {
        AttendancePolicy policy = new AttendancePolicy();
        policy.setName("Example policy " + UUID.randomUUID());
        policy.setLateGraceMinutes(10);
        policy.setMinimumFullDayMinutes(480);
        policy.setMinimumHalfDayMinutes(240);
        Shift shift = new Shift();
        shift.setName("Example Morning Shift");
        shift.setStartTime(LocalTime.of(9, 0));
        shift.setEndTime(LocalTime.of(18, 0));
        shift.setAttendancePolicy(policies.save(policy));
        EmployeeShift assignment = new EmployeeShift();
        assignment.setEmployee(employee);
        assignment.setShift(shifts.save(shift));
        assignment.setAssignedBy(hr);
        assignment.setEffectiveFrom(LocalDate.of(2025, 1, 1));
        shiftAssignments.save(assignment);
    }

    private Employee employee(String name, String designation, Role role, Employee manager, boolean enabled) {
        Employee person = new Employee();
        person.setUser(user(name, role, enabled));
        person.setDepartment(department);
        person.setManager(manager);
        person.setDesignation(designation);
        person.setEmployeeCode(UUID.randomUUID().toString().substring(0, 16));
        person.setJoinDate(LocalDate.of(2025, 1, 1));
        person.setPhoneNumber("0000000000");
        person.setAddress("Original address");
        return employees.save(person);
    }

    private User user(String name, Role role, boolean enabled) {
        User user = new User();
        user.setName(name);
        user.setEmail(UUID.randomUUID() + "@example.test");
        user.setPasswordHash("test-only");
        user.setRole(role);
        user.setEnabled(enabled);
        user.setApprovalStatus(ApprovalStatus.APPROVED);
        return users.save(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateToken(user.getEmail());
    }
}
