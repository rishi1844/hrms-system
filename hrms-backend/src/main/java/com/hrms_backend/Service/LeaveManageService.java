package com.hrms_backend.Service;

import com.hrms_backend.DTO.LeaveManageRes;
import com.hrms_backend.DTO.LeaveBalanceAdjustReq;

import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.LeaveManage;
import com.hrms_backend.Entity.LeavePolicy;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Entity.Role;
import com.hrms_backend.Entity.User;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import com.hrms_backend.Repository.LeaveManageRepo;
import com.hrms_backend.Repository.LeavePolicyRepo;
import com.hrms_backend.Repository.EmployeeRepo;

import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class LeaveManageService {

    private final LeaveManageRepo leaveManageRepo;
    private final LeavePolicyRepo leavePolicyRepo;
    private final EmployeeRepo employeeRepo;
    private final UserRepository userRepo;
    private final LeaveAdjustmentHistoryService historyService;
    private final AuditLogService auditLogs;

    public LeaveManageService(LeaveManageRepo leaveManageRepo, LeavePolicyRepo leavePolicyRepo, EmployeeRepo employeeRepo,
                              UserRepository userRepo, LeaveAdjustmentHistoryService historyService, AuditLogService auditLogs) {
        this.leaveManageRepo = leaveManageRepo;
        this.leavePolicyRepo = leavePolicyRepo;
        this.employeeRepo = employeeRepo;
        this.userRepo = userRepo;
        this.historyService = historyService;
        this.auditLogs = auditLogs;
    }

    // 1. Initialize Employee Leave Balance

    @Transactional
    public List<LeaveManageRes> initializeLeaveBalance(Long employeeId, Integer leaveYear) {

        validateYear(leaveYear);

        Employee employee = employeeRepo.findById(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));

        List<LeavePolicy> policies = leavePolicyRepo.findByLeaveYear(leaveYear);

        if (policies.isEmpty()) {
            throw new BadRequestException("No leave policies configured for year: " + leaveYear);
        }

        for (LeavePolicy policy : policies) {

            if (policy.getLeaveType() == LeaveType.UNPAID) {
                continue;
            }

            boolean alreadyExists = leaveManageRepo.existsByEmployee_IdAndLeaveTypeAndLeaveYear(employeeId, policy.getLeaveType(), leaveYear);

            if (alreadyExists) {
                continue;
            }

            LeaveManage leaveManage = new LeaveManage();

            leaveManage.setEmployee(employee);

            leaveManage.setLeaveType(policy.getLeaveType());

            leaveManage.setLeaveYear(leaveYear);

            leaveManage.setTotalLeaves(policy.getAnnualAllocation());

            leaveManage.setUsedLeaves(0);

            leaveManage.setPendingLeaves(0);

            leaveManageRepo.save(leaveManage);
        }

        leaveManageRepo.flush();

        return getEmployeeLeaveBalances(employeeId, leaveYear);
    }

    // 2. Get All Employee Leave Balances

    public Page<LeaveManageRes> getAllLeaveBalances(Integer leaveYear, Pageable pageable) {

        validateYear(leaveYear);

        return leaveManageRepo.findByLeaveYear(leaveYear, pageable).map(this::convertToResponse);
    }

    // 3. Get Leave Balance By ID

    public LeaveManageRes getLeaveBalanceById(Long id) {

        LeaveManage leaveManage = leaveManageRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Leave balance not found with id: " + id));

        return convertToResponse(leaveManage);
    }

    // 4. Get Employee Leave Balances

    public List<LeaveManageRes> getEmployeeLeaveBalances(Long employeeId, Integer leaveYear) {

        validateYear(leaveYear);

        if (!employeeRepo.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }

        return findEmployeeLeaveBalances(employeeId, leaveYear);
    }

    // 5. Get My Leave Balances

    public List<LeaveManageRes> getMyLeaveBalances(String email, Integer leaveYear) {

        validateYear(leaveYear);

        Employee employee = employeeRepo.findByUser_Email(email).orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        return findEmployeeLeaveBalances(employee.getId(), leaveYear);
    }

    List<LeaveManageRes> findEmployeeLeaveBalances(Long employeeId, Integer leaveYear) {
        return leaveManageRepo.findByEmployee_IdAndLeaveYear(employeeId, leaveYear).stream().map(this::convertToResponse).toList();
    }

    // 6. Get Leave Balances By Leave Type

    public Page<LeaveManageRes> getLeaveBalancesByType(LeaveType leaveType, Integer leaveYear, Pageable pageable) {

        validateYear(leaveYear);

        if (leaveType == null) {
            throw new BadRequestException("Leave type is required");
        }

        if (leaveType == LeaveType.UNPAID) {
            throw new BadRequestException("Unpaid leave does not have an allocated balance");
        }

        return leaveManageRepo.findByLeaveTypeAndLeaveYear(leaveType, leaveYear, pageable).map(this::convertToResponse);
    }

    // 7. Adjust Employee Leave Balance
    @Transactional
    public LeaveManageRes adjustLeaveBalance(
            Long id,
            LeaveBalanceAdjustReq req,
            String email
    ) {

        // Fetch authenticated user

        User adjustedBy = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Authenticated user not found"
                ));

        // Verify role

        if (adjustedBy.getRole() != Role.HR
                && adjustedBy.getRole() != Role.ADMIN) {

            throw new AccessDeniedException(
                    "Only HR or Admin can adjust leave balances"
            );
        }

        // Fetch existing leave balance

        LeaveManage leaveManage = leaveManageRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave balance not found with id: " + id
                ));

        // Validate request

        if (req == null) {
            throw new BadRequestException(
                    "Adjustment request is required"
            );
        }

        if (req.getAdjustmentDays() == null) {
            throw new BadRequestException(
                    "Adjustment days are required"
            );
        }

        if (req.getAdjustmentDays() == 0) {
            throw new BadRequestException(
                    "Adjustment days cannot be zero"
            );
        }

        if (req.getReason() == null
                || req.getReason().isBlank()) {

            throw new BadRequestException(
                    "Adjustment reason is required"
            );
        }

        if (req.getReason().length() > 500) {
            throw new BadRequestException(
                    "Adjustment reason cannot exceed 500 characters"
            );
        }

        // Store previous total

        Integer previousTotal = leaveManage.getTotalLeaves();

        // Calculate new total

        long newTotalLeaves =
                (long) previousTotal
                        + req.getAdjustmentDays();

        long committedLeaves =
                (long) leaveManage.getUsedLeaves()
                        + leaveManage.getPendingLeaves();

        if (newTotalLeaves < committedLeaves) {
            throw new BadRequestException(
                    "Total leaves cannot be less than used and pending leaves"
            );
        }

        if (newTotalLeaves > Integer.MAX_VALUE) {
            throw new BadRequestException(
                    "Total leave allocation exceeds the allowed limit"
            );
        }

        // Update leave balance

        leaveManage.setTotalLeaves((int) newTotalLeaves);

        LeaveManage savedBalance =
                leaveManageRepo.saveAndFlush(leaveManage);

        // Record adjustment history

        historyService.recordAdjustment(
                savedBalance,
                previousTotal,
                req.getAdjustmentDays(),
                req.getReason(),
                adjustedBy
        );
        auditLogs.record(AuditAction.LEAVE_BALANCE_ADJUSTED, savedBalance.getId(), adjustedBy.getId());

        return convertToResponse(savedBalance);
    }
    // 8. Validate Leave Year

    private void validateYear(Integer leaveYear) {

        if (leaveYear == null || leaveYear < 2000 || leaveYear > 9999) {

            throw new BadRequestException("Invalid leave year");
        }
    }

    // 9. Convert Entity To Response DTO

    private LeaveManageRes convertToResponse(LeaveManage leaveManage) {

        LeaveManageRes response = new LeaveManageRes();

        response.setId(leaveManage.getId());

        response.setEmployeeId(leaveManage.getEmployee().getId());

        response.setLeaveType(leaveManage.getLeaveType());

        response.setLeaveYear(leaveManage.getLeaveYear());

        response.setTotalLeaves(leaveManage.getTotalLeaves());

        response.setUsedLeaves(leaveManage.getUsedLeaves());

        response.setPendingLeaves(leaveManage.getPendingLeaves());

        response.setRemainingLeaves(leaveManage.getTotalLeaves() - leaveManage.getUsedLeaves());

        response.setAvailableLeaves(leaveManage.getTotalLeaves() - leaveManage.getUsedLeaves() - leaveManage.getPendingLeaves());

        response.setCreatedDate(leaveManage.getCreatedDate());

        response.setUpdatedDate(leaveManage.getUpdatedDate());

        return response;
    }
}
