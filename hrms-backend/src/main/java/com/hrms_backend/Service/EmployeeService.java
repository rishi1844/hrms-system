package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmpReq;
import com.hrms_backend.DTO.EmpRes;
import com.hrms_backend.DTO.EmployeeLifecycleDto.History;
import com.hrms_backend.DTO.EmployeeLifecycleDto.Resignation;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Department;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.EmploymentHistory;
import com.hrms_backend.Entity.EmploymentHistory.Event;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.DepartmentRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.EmploymentHistoryRepo;
import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.LeaveRepo;
import com.hrms_backend.Repository.PayrollRepo;
import com.hrms_backend.Repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Service
public class EmployeeService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final EmployeeRepo employeeRepo;
    private final UserRepository userRepo;
    private final DepartmentRepo departmentRepo;
    private final EmploymentHistoryRepo employmentHistoryRepo;
    private final AttendenceRepo attendanceRepo;
    private final LeaveRepo leaveRepo;
    private final PayrollRepo payrollRepo;
    private final AuditLogService auditLogs;

    public EmployeeService(
            EmployeeRepo employeeRepo,
            UserRepository userRepo,
            DepartmentRepo departmentRepo,
            EmploymentHistoryRepo employmentHistoryRepo,
            AttendenceRepo attendanceRepo,
            LeaveRepo leaveRepo,
            PayrollRepo payrollRepo,
            AuditLogService auditLogs
    ) {
        this.employeeRepo = employeeRepo;
        this.userRepo = userRepo;
        this.departmentRepo = departmentRepo;
        this.employmentHistoryRepo = employmentHistoryRepo;
        this.attendanceRepo = attendanceRepo;
        this.leaveRepo = leaveRepo;
        this.payrollRepo = payrollRepo;
        this.auditLogs = auditLogs;
    }

    // 1. Create Employee
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes createEmployee(EmpReq request, String actorEmail) {

        validateSqlDate(request.getJoinDate(), "Joining date");

        User user = userRepo.findById(request.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (user.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ResourceConflictException(
                    "User must be approved before creating an employee profile"
            );
        }

        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new ResourceConflictException(
                    "Cannot create an employee profile for a disabled user"
            );
        }

        if (employeeRepo.existsByUser_Id(user.getId())) {
            throw new ResourceConflictException(
                    "Employee already exists"
            );
        }

        if (employeeRepo.existsByEmployeeCode(request.getEmployeeCode())) {
            throw new ResourceConflictException(
                    "Employee code already exists"
            );
        }

        // Fetch and validate Department
        Department department = getActiveDepartment(
                request.getDepartmentId()
        );

        Employee employee = new Employee();

        employee.setUser(user);
        employee.setDepartment(department);
        employee.setEmployeeCode(request.getEmployeeCode());
        employee.setDesignation(request.getDesignation());
        employee.setJoinDate(request.getJoinDate());
        employee.setPhoneNumber(request.getPhoneNumber());
        employee.setAddress(request.getAddress());

        if (request.getManagerId() != null) {
            Employee manager = getActiveManager(request.getManagerId());

            if (manager.getUser().getId().equals(user.getId())) {
                throw new ResourceConflictException(
                        "Employee cannot be their own manager"
                );
            }

            employee.setManager(manager);
        }

        Employee savedEmployee = employeeRepo.save(employee);
        Long actor = actorId(actorEmail);
        recordHistory(savedEmployee, Event.ONBOARDED, now(), actor);
        auditLogs.record(AuditAction.EMPLOYEE_CREATED, savedEmployee.getId(), actor);

        return convertToResponse(savedEmployee);
    }

    // 2. Get All Employees with Pagination
    @Transactional(readOnly = true)
    public Page<EmpRes> getAllEmployees(Pageable pageable) {

        return employeeRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get Employee By ID
    @Transactional(readOnly = true)
    public EmpRes getEmployeeById(Long id) {

        Employee employee = employeeRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee not found with ID: " + id
                        ));

        return convertToResponse(employee);
    }

    // 4. Update Employee
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes updateEmployee(Long id, EmpReq request, String actorEmail) {

        Employee employee = lockEmployee(id);

        if (!employee.getEmployeeCode().equals(request.getEmployeeCode())
                && employeeRepo.existsByEmployeeCode(request.getEmployeeCode())) {

            throw new ResourceConflictException(
                    "Employee code already exists"
            );
        }

        Long managerId = employee.getManager() == null ? null : employee.getManager().getId();
        boolean departmentChanged = !employee.getDepartment().getId().equals(request.getDepartmentId());
        boolean managerChanged = !Objects.equals(managerId, request.getManagerId());
        boolean joiningDateChanged = !employee.getJoinDate().equals(request.getJoinDate());
        boolean employmentChanged = departmentChanged || managerChanged || joiningDateChanged
                || !employee.getDesignation().equals(request.getDesignation())
                || !employee.getEmployeeCode().equals(request.getEmployeeCode());
        boolean contactChanged = !Objects.equals(employee.getPhoneNumber(), request.getPhoneNumber())
                || !Objects.equals(employee.getAddress(), request.getAddress());
        if (!employmentChanged && !contactChanged) {
            return convertToResponse(employee);
        }

        Long actor = actorId(actorEmail);
        if (employmentChanged) {
            requireOpenEmployment(employee);
            if (joiningDateChanged) {
                validateJoiningDateChange(employee, request.getJoinDate());
            }
            Department department = departmentChanged ? getActiveDepartment(request.getDepartmentId()) : employee.getDepartment();
            Employee manager = employee.getManager();
            if (managerChanged) {
                manager = request.getManagerId() == null ? null : getActiveManager(request.getManagerId());
                validateManagerHierarchy(employee, manager);
            }
            LocalDateTime changedAt = now();
            ensureHistoryBaseline(employee, changedAt, actor);
            employee.setEmployeeCode(request.getEmployeeCode());
            employee.setDepartment(department);
            employee.setManager(manager);
            employee.setDesignation(request.getDesignation());
            employee.setJoinDate(request.getJoinDate());
            recordHistory(employee, Event.EMPLOYMENT_UPDATED, changedAt, actor);
        }
        employee.setPhoneNumber(request.getPhoneNumber());
        employee.setAddress(request.getAddress());
        auditLogs.record(AuditAction.EMPLOYEE_UPDATED, id, actor);

        return convertToResponse(employee);
    }

    // 5. Deactivate Employee
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes deactivateEmployee(Long id, String actorEmail) {

        Employee employee = lockEmployee(id);
        requireOpenEmployment(employee);

        User user = employee.getUser();

        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new ResourceConflictException(
                    "Employee is already deactivated"
            );
        }

        recordAccountStatus(employee, false, Event.DEACTIVATED, actorEmail);

        return convertToResponse(employee);
    }

    // 6. Activate Employee
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes activateEmployee(Long id, String actorEmail) {

        Employee employee = lockEmployee(id);
        requireOpenEmployment(employee);
        if (employee.getLastWorkingDate() != null && today().isAfter(employee.getLastWorkingDate())) {
            throw new ResourceConflictException("The employee's last working date has passed");
        }

        User user = employee.getUser();

        if (Boolean.TRUE.equals(user.getEnabled())) {
            throw new ResourceConflictException(
                    "Employee is already enabled"
            );
        }

        if (user.getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ResourceConflictException(
                    "Only approved employees can be activated"
            );
        }

        if (!Boolean.TRUE.equals(employee.getDepartment().getEnabled())) {
            throw new ResourceConflictException(
                    "Employee cannot be activated because the department is inactive"
            );
        }

        recordAccountStatus(employee, true, Event.ACTIVATED, actorEmail);

        return convertToResponse(employee);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes recordResignation(Long id, Resignation request, String actorEmail) {
        Employee employee = lockEmployee(id);
        requireOpenEmployment(employee);
        validateSqlDate(request.resignationDate(), "Resignation date");
        validateSqlDate(request.lastWorkingDate(), "Last working date");
        LocalDateTime changedAt = now();
        if (request.resignationDate().isBefore(employee.getJoinDate())
                || request.resignationDate().isAfter(changedAt.toLocalDate())) {
            throw new BadRequestException("Resignation date must be between the joining date and today");
        }
        if (request.lastWorkingDate().isBefore(request.resignationDate())) {
            throw new BadRequestException("Last working date cannot be before resignation date");
        }
        if (!request.resignationDate().equals(employee.getResignationDate())
                || !request.lastWorkingDate().equals(employee.getLastWorkingDate())) {
            Long actor = actorId(actorEmail);
            ensureHistoryBaseline(employee, changedAt, actor);
            employee.setResignationDate(request.resignationDate());
            employee.setLastWorkingDate(request.lastWorkingDate());
            recordHistory(employee, Event.RESIGNATION_RECORDED, changedAt, actor);
            auditLogs.record(AuditAction.EMPLOYEE_RESIGNATION_RECORDED, id, actor);
        }
        return convertToResponse(employee);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes withdrawResignation(Long id, String actorEmail) {
        Employee employee = lockEmployee(id);
        requireOpenEmployment(employee);
        if (employee.getResignationDate() != null) {
            LocalDateTime changedAt = now();
            Long actor = actorId(actorEmail);
            ensureHistoryBaseline(employee, changedAt, actor);
            employee.setResignationDate(null);
            employee.setLastWorkingDate(null);
            recordHistory(employee, Event.RESIGNATION_WITHDRAWN, changedAt, actor);
            auditLogs.record(AuditAction.EMPLOYEE_RESIGNATION_WITHDRAWN, id, actor);
        }
        return convertToResponse(employee);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmpRes completeExit(Long id, String actorEmail) {
        Employee employee = lockEmployee(id);
        if (employee.getExitedAt() != null) {
            return convertToResponse(employee);
        }
        LocalDateTime changedAt = now();
        if (employee.getLastWorkingDate() == null || !changedAt.toLocalDate().isAfter(employee.getLastWorkingDate())) {
            throw new ResourceConflictException("Exit can be completed after the recorded last working date");
        }
        Long actor = actorId(actorEmail);
        ensureHistoryBaseline(employee, changedAt, actor);
        employee.setExitedAt(changedAt);
        employee.getUser().setEnabled(false);
        recordHistory(employee, Event.EXITED, changedAt, actor);
        auditLogs.record(AuditAction.EMPLOYEE_EXIT_COMPLETED, id, actor);
        return convertToResponse(employee);
    }

    @Transactional(readOnly = true)
    public Page<History> getEmploymentHistory(Long id, Pageable pageable) {
        if (!employeeRepo.existsById(id)) {
            throw new ResourceNotFoundException("Employee not found");
        }
        return employmentHistoryRepo.findByEmployee_Id(id, PageRequest.of(pageable.getPageNumber(),
                        Math.min(pageable.getPageSize(), 100), Sort.by(Sort.Direction.DESC, "id")))
                .map(entry -> new History(entry.getId(), entry.getEvent(), entry.getRecordedAt(),
                        entry.getRecordedByUserId(), entry.getStatus(), entry.getEmployeeCode(), entry.getDepartmentId(),
                        entry.getDepartmentName(), entry.getDesignation(), entry.getManagerId(), entry.getManagerName(),
                        entry.getJoinDate(), entry.getResignationDate(), entry.getLastWorkingDate()));
    }

    // 7. Find Employees By Department Name
    @Transactional(readOnly = true)
    public Page<EmpRes> findEmployeesByDepartment(
            String department,
            Pageable pageable
    ) {

        if (department == null || department.isBlank()) {
            throw new IllegalArgumentException(
                    "Department name is required"
            );
        }

        return employeeRepo
                .findByDepartment_NameIgnoreCase(
                        department.trim(),
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 8. Search Employees By Name Or Email
    @Transactional(readOnly = true)
    public Page<EmpRes> searchEmployee(
            String keyword,
            Pageable pageable
    ) {

        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException(
                    "Keyword is required"
            );
        }

        String searchKeyword = keyword.trim();

        return employeeRepo
                .findByUser_NameContainingIgnoreCaseOrUser_EmailContainingIgnoreCase(
                        searchKeyword,
                        searchKeyword,
                        pageable
                )
                .map(this::convertToResponse);
    }



    // Helper: Find an active Department
    private Department getActiveDepartment(Long departmentId) {

        Department department = departmentRepo.findById(departmentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Department not found with ID: " + departmentId
                        ));

        if (!Boolean.TRUE.equals(department.getEnabled())) {
            throw new ResourceConflictException(
                    "Cannot assign employee to an inactive department"
            );
        }

        return department;
    }

    private Employee getActiveManager(Long managerId) {

        Employee manager = employeeRepo.findByIdForUpdate(managerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Manager not found"));

        if (!Boolean.TRUE.equals(manager.getUser().getEnabled()) || manager.getExitedAt() != null
                || (manager.getLastWorkingDate() != null && today().isAfter(manager.getLastWorkingDate()))) {
            throw new ResourceConflictException("Manager is inactive");
        }

        if (manager.getUser().getApprovalStatus() != ApprovalStatus.APPROVED) {
            throw new ResourceConflictException("Manager is not approved");
        }

        return manager;
    }

    private void validateManagerHierarchy(
            Employee employee,
            Employee newManager
    ) {
        Employee current = newManager;
        Set<Long> visited = new HashSet<>();

        while (current != null) {

            if (current.getId().equals(employee.getId()) || !visited.add(current.getId())) {
                throw new ResourceConflictException(
                        "Circular manager hierarchy is not allowed"
                );
            }

            Employee parent = current.getManager();
            current = parent == null ? null : lockEmployee(parent.getId());
        }
    }

    private Employee lockEmployee(Long id) {
        return employeeRepo.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with ID: " + id));
    }

    private void requireOpenEmployment(Employee employee) {
        if (employee.getExitedAt() != null) {
            throw new ResourceConflictException("Employment has already been closed");
        }
    }

    private void validateJoiningDateChange(Employee employee, LocalDate newDate) {
        validateSqlDate(newDate, "Joining date");
        if (employee.getResignationDate() != null && newDate.isAfter(employee.getResignationDate())) {
            throw new BadRequestException("Joining date cannot be after resignation date");
        }
        if (newDate.isAfter(employee.getJoinDate())
                && (attendanceRepo.existsByEmployee_IdAndAttendanceDateLessThan(employee.getId(), newDate)
                || leaveRepo.existsByEmployee_IdAndStartDateLessThan(employee.getId(), newDate)
                || payrollRepo.existsByEmployee_IdAndPeriodStartLessThan(employee.getId(), newDate.withDayOfMonth(1)))) {
            throw new ResourceConflictException("Joining date cannot exclude existing attendance, leave or payroll");
        }
    }

    private void validateSqlDate(LocalDate date, String field) {
        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new BadRequestException(field + " must be between years 1000 and 9999");
        }
    }

    private void recordAccountStatus(Employee employee, boolean enabled, Event event, String actorEmail) {
        LocalDateTime changedAt = now();
        Long actor = actorId(actorEmail);
        ensureHistoryBaseline(employee, changedAt, actor);
        employee.getUser().setEnabled(enabled);
        recordHistory(employee, event, changedAt, actor);
        auditLogs.record(enabled ? AuditAction.EMPLOYEE_ACTIVATED : AuditAction.EMPLOYEE_DEACTIVATED,
                employee.getId(), actor);
    }

    private void ensureHistoryBaseline(Employee employee, LocalDateTime changedAt, Long actorId) {
        if (!employmentHistoryRepo.existsByEmployee_Id(employee.getId())) {
            recordHistory(employee, Event.BASELINE_RECORDED, changedAt, actorId);
        }
    }

    private void recordHistory(Employee employee, Event event, LocalDateTime changedAt, Long actorId) {
        employmentHistoryRepo.save(new EmploymentHistory(employee, event, changedAt, actorId));
    }

    private Long actorId(String email) {
        return userRepo.findByEmail(email).map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Employment administrator not found"));
    }

    private LocalDate today() {
        return LocalDate.now(BUSINESS_ZONE);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
    }

    @Transactional(readOnly = true)
    public Page<EmpRes> getManagerTeam(Long managerId, Pageable page){
        if(!employeeRepo.existsById(managerId)){
            throw new ResourceNotFoundException("Manager not found");
        }

        return employeeRepo.findByManager_Id(managerId, page).map(this::convertToResponse);
    }

    // Entity to Response DTO conversion
    private EmpRes convertToResponse(Employee employee) {

        EmpRes response = new EmpRes();

        response.setId(employee.getId());
        response.setUserId(employee.getUser().getId());
        response.setEmployeeCode(employee.getEmployeeCode());

        response.setName(employee.getUser().getName());
        response.setEmail(employee.getUser().getEmail());

        response.setDepartmentId(employee.getDepartment().getId());
        response.setDepartmentName(employee.getDepartment().getName());

        if (employee.getManager() != null) {
            response.setManagerId(employee.getManager().getId());
            response.setManagerName(employee.getManager().getUser().getName());
        }

        response.setDesignation(employee.getDesignation());
        response.setJoinDate(employee.getJoinDate());
        response.setPhoneNumber(employee.getPhoneNumber());
        response.setAddress(employee.getAddress());

        response.setEnabled(employee.getUser().getEnabled());
        response.setEmploymentStatus(employee.employmentStatusOn(today()));
        response.setResignationDate(employee.getResignationDate());
        response.setLastWorkingDate(employee.getLastWorkingDate());
        response.setExitedAt(employee.getExitedAt());

        return response;
    }
}
