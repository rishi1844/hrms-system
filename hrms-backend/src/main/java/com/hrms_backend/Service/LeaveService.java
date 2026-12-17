package com.hrms_backend.Service;

import com.hrms_backend.DTO.LeaveReq;
import com.hrms_backend.DTO.LeaveRes;

import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.Leave;
import com.hrms_backend.Entity.LeaveManage;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Entity.NotificationType;

import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.LeaveRepo;
import com.hrms_backend.Repository.LeaveManageRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Exception.ResourceConflictException;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class LeaveService {

    private final LeaveRepo leaveRepo;
    private final EmployeeRepo employeeRepo;
    private final LeaveManageRepo leaveManageRepo;
    private final LeaveAttendanceValidationService
            leaveAttendanceValidationService;
    private final LeaveDayCalculationService
            leaveDayCalculationService;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public LeaveService(
            LeaveRepo leaveRepo,
            EmployeeRepo employeeRepo,
            LeaveManageRepo leaveManageRepo,
            LeaveDayCalculationService leaveDayCalculationService,
            LeaveAttendanceValidationService leaveAttendanceValidationService,
            NotificationService notifications,
            AuditLogService auditLogs
    ) {

        this.leaveRepo = leaveRepo;

        this.employeeRepo = employeeRepo;

        this.leaveManageRepo = leaveManageRepo;

        this.leaveDayCalculationService =
                leaveDayCalculationService;

        this.leaveAttendanceValidationService =
                leaveAttendanceValidationService;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    // 1. Employee applies for leave

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRes applyLeave(
            String email,
            LeaveReq request
    ) {

        validateLeaveRequest(request);

        Long employeeId = employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        // Serialize leave applications for this employee

        Employee employee = employeeRepo.findByIdForUpdate(
                employeeId
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "Employee not found"
                ));

        if (!Boolean.TRUE.equals(
                employee.getUser().getEnabled()
        )) {

            throw new ResourceConflictException(
                    "Inactive employee cannot apply for leave"
            );
        }

        validateEmploymentDates(employee, request.getStartDate(), request.getEndDate());

        // Calculate actual leave days

        int chargeableDays =
                leaveDayCalculationService.calculateLeaveDays(
                        request.getStartDate(),
                        request.getEndDate()
                );

        if (chargeableDays <= 0) {
            throw new BadRequestException(
                    "Selected dates do not contain chargeable leave days"
            );
        }

        // Check overlapping leaves

        boolean overlappingLeave = leaveRepo
                .existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        employee.getId(),
                        List.of(
                                LeaveStatus.PENDING,
                                LeaveStatus.APPROVED
                        ),
                        request.getEndDate(),
                        request.getStartDate()
                );

        if (overlappingLeave) {
            throw new ResourceConflictException(
                    "A leave application already exists for the selected dates"
            );
        }

        Leave leave = new Leave();
        leave.setEmployee(employee);
        leave.setStartDate(request.getStartDate());
        leave.setEndDate(request.getEndDate());
        leaveAttendanceValidationService.validateNoAttendanceConflict(leave);

        // Reserve paid leave balance

        if (request.getLeaveType() != LeaveType.UNPAID) {

            LeaveManage leaveManage = getLeaveBalance(
                    employee.getId(),
                    request.getLeaveType(),
                    request.getStartDate().getYear()
            );

            int availableLeaves =
                    leaveManage.getTotalLeaves()
                            - leaveManage.getUsedLeaves()
                            - leaveManage.getPendingLeaves();

            if (chargeableDays > availableLeaves) {
                throw new ResourceConflictException(
                        "Insufficient leave balance. Available leaves: "
                                + availableLeaves
                );
            }

            leaveManage.setPendingLeaves(
                    leaveManage.getPendingLeaves()
                            + chargeableDays
            );

            leaveManageRepo.saveAndFlush(leaveManage);
        }

        // Create leave application

        leave.setLeaveType(request.getLeaveType());

        leave.setReason(request.getReason().trim());

        leave.setChargeableDays(chargeableDays);

        leave.setStatus(LeaveStatus.PENDING);

        leave.setAppliedAt(getToday());

        return convertToResponse(
                leaveRepo.saveAndFlush(leave)
        );
    }

    // 2. Employee sees own leave history

    public Page<LeaveRes> getMyLeaves(
            String email,
            Pageable pageable
    ) {

        Employee employee = getLoggedInEmployee(email);

        return leaveRepo
                .findByEmployee_Id(
                        employee.getId(),
                        pageable
                )
                .map(this::convertToResponse);
    }

    List<LeaveRes> getRecentRequests(Long employeeId) {
        return leaveRepo.findTop5ByEmployee_IdOrderByAppliedAtDescIdDesc(employeeId).stream()
                .map(this::convertToResponse)
                .toList();
    }

    Page<LeaveRes> getPendingRequestsForEmployee(Long employeeId, Pageable pageable) {
        return leaveRepo.findByEmployee_IdAndStatus(employeeId, LeaveStatus.PENDING, pageable)
                .map(this::convertToResponse);
    }

    // 3. HR/Admin sees pending leave applications

    public Page<LeaveRes> getPendingLeaves(
            Pageable pageable
    ) {

        return leaveRepo
                .findByStatus(
                        LeaveStatus.PENDING,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 4. HR/Admin approves leave

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LeaveRes approveLeave(Long leaveId, String actorEmail) {

        Leave leave = getLeaveById(leaveId);

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new ResourceConflictException(
                    "Only pending leaves can be approved"
            );
        }

        Employee employee = employeeRepo.findByIdForUpdate(leave.getEmployee().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        validateEmploymentDates(employee, leave.getStartDate(), leave.getEndDate());
        leaveAttendanceValidationService.validateNoAttendanceConflict(leave);

        int chargeableDays = getChargeableDays(leave);

        if (leave.getLeaveType() != LeaveType.UNPAID) {

            LeaveManage leaveManage = getLeaveBalance(
                    leave.getEmployee().getId(),
                    leave.getLeaveType(),
                    leave.getStartDate().getYear()
            );

            validatePendingBalance(
                    leaveManage,
                    chargeableDays
            );

            // Move pending leaves to used leaves

            leaveManage.setPendingLeaves(
                    leaveManage.getPendingLeaves()
                            - chargeableDays
            );

            leaveManage.setUsedLeaves(
                    leaveManage.getUsedLeaves()
                            + chargeableDays
            );

            leaveManageRepo.saveAndFlush(leaveManage);
        }

        leave.setStatus(LeaveStatus.APPROVED);

        Leave saved = leaveRepo.saveAndFlush(leave);
        notifications.record(employee.getUser(), NotificationType.LEAVE_APPROVED, saved.getId());
        auditLogs.recordForEmail(AuditAction.LEAVE_APPROVED, saved.getId(), actorEmail);
        return convertToResponse(saved);
    }

    // 5. HR/Admin rejects leave

    @Transactional
    public LeaveRes rejectLeave(
            Long leaveId,
            String rejectionReason,
            String actorEmail
    ) {

        Leave leave = getLeaveById(leaveId);

        if (leave.getStatus() != LeaveStatus.PENDING) {
            throw new ResourceConflictException(
                    "Only pending leaves can be rejected"
            );
        }

        if (rejectionReason == null
                || rejectionReason.isBlank()) {

            throw new BadRequestException(
                    "Rejection reason is required"
            );
        }

        if (rejectionReason.length() > 500) {
            throw new BadRequestException(
                    "Rejection reason cannot exceed 500 characters"
            );
        }

        int chargeableDays = getChargeableDays(leave);

        if (leave.getLeaveType() != LeaveType.UNPAID) {

            LeaveManage leaveManage = getLeaveBalance(
                    leave.getEmployee().getId(),
                    leave.getLeaveType(),
                    leave.getStartDate().getYear()
            );

            validatePendingBalance(
                    leaveManage,
                    chargeableDays
            );

            // Release reserved leaves

            leaveManage.setPendingLeaves(
                    leaveManage.getPendingLeaves()
                            - chargeableDays
            );

            leaveManageRepo.saveAndFlush(leaveManage);
        }

        leave.setStatus(LeaveStatus.REJECTED);

        leave.setRejectionReason(
                rejectionReason.trim()
        );

        Leave saved = leaveRepo.saveAndFlush(leave);
        notifications.record(saved.getEmployee().getUser(), NotificationType.LEAVE_REJECTED, saved.getId());
        auditLogs.recordForEmail(AuditAction.LEAVE_REJECTED, saved.getId(), actorEmail);
        return convertToResponse(saved);
    }

    // 6. Employee cancels own leave

    @Transactional
    public LeaveRes cancelLeave(
            String email,
            Long leaveId
    ) {

        Employee employee = getLoggedInEmployee(email);

        Leave leave = getLeaveById(leaveId);

        // Ownership validation

        if (!Objects.equals(
                leave.getEmployee().getId(),
                employee.getId()
        )) {

            throw new AccessDeniedException(
                    "You cannot cancel another employee's leave"
            );
        }

        if (leave.getStatus() != LeaveStatus.PENDING
                && leave.getStatus() != LeaveStatus.APPROVED) {

            throw new ResourceConflictException(
                    "Only pending or approved leaves can be cancelled"
            );
        }

        // Approved leaves can only be cancelled
        // before their start date

        if (leave.getStatus() == LeaveStatus.APPROVED
                && !getToday().isBefore(leave.getStartDate())) {

            throw new ResourceConflictException(
                    "Approved leave cannot be cancelled after it has started"
            );
        }

        int chargeableDays = getChargeableDays(leave);

        if (leave.getLeaveType() != LeaveType.UNPAID) {

            LeaveManage leaveManage = getLeaveBalance(
                    employee.getId(),
                    leave.getLeaveType(),
                    leave.getStartDate().getYear()
            );

            if (leave.getStatus() == LeaveStatus.PENDING) {

                validatePendingBalance(
                        leaveManage,
                        chargeableDays
                );

                leaveManage.setPendingLeaves(
                        leaveManage.getPendingLeaves()
                                - chargeableDays
                );

            } else {

                if (leaveManage.getUsedLeaves()
                        < chargeableDays) {

                    throw new ResourceConflictException(
                            "Used leave balance is inconsistent"
                    );
                }

                leaveManage.setUsedLeaves(
                        leaveManage.getUsedLeaves()
                                - chargeableDays
                );
            }

            leaveManageRepo.saveAndFlush(leaveManage);
        }

        leave.setStatus(LeaveStatus.CANCELLED);

        return convertToResponse(
                leaveRepo.saveAndFlush(leave)
        );
    }

    // 7. Get leaves by date range

    public Page<LeaveRes> getLeavesByDateRange(
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable
    ) {

        if (fromDate == null || toDate == null) {
            throw new BadRequestException(
                    "From date and to date are required"
            );
        }

        if (fromDate.isAfter(toDate)) {
            throw new BadRequestException(
                    "From date cannot be after to date"
            );
        }

        return leaveRepo
                .findByStartDateLessThanEqualAndEndDateGreaterThanEqual(
                        toDate,
                        fromDate,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 8. Find logged-in employee

    private Employee getLoggedInEmployee(String email) {

        return employeeRepo.findByUser_Email(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee profile not found"
                        ));
    }

    // 9. Find leave by ID

    private Leave getLeaveById(Long leaveId) {

        return leaveRepo.findById(leaveId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Leave application not found"
                        ));
    }

    // 10. Find employee leave balance

    private LeaveManage getLeaveBalance(
            Long employeeId,
            LeaveType leaveType,
            Integer leaveYear
    ) {

        return leaveManageRepo
                .findByEmployee_IdAndLeaveTypeAndLeaveYear(
                        employeeId,
                        leaveType,
                        leaveYear
                )
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "Leave balance has not been initialized for "
                                        + leaveType
                                        + " in year "
                                        + leaveYear
                        ));
    }

    // 11. Validate leave request

    private void validateLeaveRequest(LeaveReq request) {

        if (request == null) {
            throw new BadRequestException(
                    "Leave request is required"
            );
        }

        if (request.getLeaveType() == null) {
            throw new BadRequestException(
                    "Leave type is required"
            );
        }

        if (request.getStartDate() == null
                || request.getEndDate() == null) {

            throw new BadRequestException(
                    "Start date and end date are required"
            );
        }

        if (request.getStartDate()
                .isAfter(request.getEndDate())) {

            throw new BadRequestException(
                    "Start date cannot be after end date"
            );
        }

        if (request.getStartDate().isBefore(getToday())) {
            throw new BadRequestException(
                    "Leave cannot be applied for past dates"
            );
        }

        if (request.getReason() == null
                || request.getReason().isBlank()) {

            throw new BadRequestException(
                    "Leave reason is required"
            );
        }

        if (request.getReason().length() > 500) {
            throw new BadRequestException(
                    "Leave reason cannot exceed 500 characters"
            );
        }
    }

    // 12. Validate reserved pending balance

    private void validateEmploymentDates(Employee employee, LocalDate start, LocalDate end) {
        if (!employee.includesEmploymentDates(start, end)) {
            throw new ResourceConflictException("Leave dates are outside the employment period");
        }
    }

    private void validatePendingBalance(
            LeaveManage leaveManage,
            int chargeableDays
    ) {

        if (leaveManage.getPendingLeaves()
                < chargeableDays) {

            throw new ResourceConflictException(
                    "Pending leave balance is inconsistent"
            );
        }
    }

    // 13. Validate stored chargeable days

    private int getChargeableDays(Leave leave) {

        if (leave.getChargeableDays() == null
                || leave.getChargeableDays() <= 0) {

            throw new ResourceConflictException(
                    "Invalid stored chargeable leave days"
            );
        }

        return leave.getChargeableDays();
    }

    // 14. Get current date in India

    private LocalDate getToday() {

        return LocalDate.now(
                ZoneId.of("Asia/Kolkata")
        );
    }

    // 15. Convert entity to response DTO

    private LeaveRes convertToResponse(Leave leave) {

        LeaveRes response = new LeaveRes();

        response.setId(leave.getId());

        response.setEmployeeId(
                leave.getEmployee().getId()
        );

        response.setEmployeeName(
                leave.getEmployee().getUser().getName()
        );

        response.setLeaveType(leave.getLeaveType());

        response.setStartDate(leave.getStartDate());

        response.setEndDate(leave.getEndDate());

        response.setChargeableDays(
                leave.getChargeableDays()
        );

        response.setReason(leave.getReason());

        response.setStatus(leave.getStatus());

        response.setAppliedAt(leave.getAppliedAt());

        response.setRejectionReason(
                leave.getRejectionReason()
        );

        return response;
    }
}
