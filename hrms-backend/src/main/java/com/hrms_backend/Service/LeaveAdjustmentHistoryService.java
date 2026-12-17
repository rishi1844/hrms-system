package com.hrms_backend.Service;

import com.hrms_backend.DTO.LeaveAdjustmentHistoryRes;
import com.hrms_backend.Entity.LeaveAdjustmentHistory;
import com.hrms_backend.Entity.LeaveManage;
import com.hrms_backend.Entity.User;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import com.hrms_backend.Repository.LeaveAdjustmentHistoryRepo;
import com.hrms_backend.Repository.LeaveManageRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

@Service
@Transactional(readOnly = true)
public class LeaveAdjustmentHistoryService {

    private final LeaveAdjustmentHistoryRepo historyRepo;
    private final LeaveManageRepo leaveManageRepo;
    private final EmployeeRepo employeeRepo;
    private final UserRepository userRepo;

    public LeaveAdjustmentHistoryService(
            LeaveAdjustmentHistoryRepo historyRepo,
            LeaveManageRepo leaveManageRepo,
            EmployeeRepo employeeRepo,
            UserRepository userRepo
    ) {
        this.historyRepo = historyRepo;
        this.leaveManageRepo = leaveManageRepo;
        this.employeeRepo = employeeRepo;
        this.userRepo = userRepo;
    }

    // 1. Save adjustment history

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAdjustment(
            LeaveManage leaveManage,
            Integer previousTotal,
            Integer adjustmentDays,
            String reason,
            User adjustedBy
    ) {

        LeaveAdjustmentHistory history =
                new LeaveAdjustmentHistory();

        history.setLeaveManage(leaveManage);

        history.setPreviousTotalLeaves(previousTotal);

        history.setAdjustmentDays(adjustmentDays);

        history.setNewTotalLeaves(
                leaveManage.getTotalLeaves()
        );

        history.setReason(reason.trim());

        history.setAdjustedBy(adjustedBy);

        historyRepo.saveAndFlush(history);
    }

    // 2. Get all adjustment histories

    public Page<LeaveAdjustmentHistoryRes> getAllHistories(
            Pageable pageable
    ) {

        return historyRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get history by ID

    public LeaveAdjustmentHistoryRes getHistoryById(Long id) {

        LeaveAdjustmentHistory history = historyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Adjustment history not found with id: " + id
                ));

        return convertToResponse(history);
    }

    // 4. Get employee adjustment history

    public Page<LeaveAdjustmentHistoryRes> getEmployeeHistory(
            Long employeeId,
            Pageable pageable
    ) {

        if (!employeeRepo.existsById(employeeId)) {
            throw new ResourceNotFoundException(
                    "Employee not found with id: " + employeeId
            );
        }

        return historyRepo
                .findByLeaveManage_Employee_Id(
                        employeeId,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 5. Get history by leave balance ID

    public Page<LeaveAdjustmentHistoryRes> getBalanceHistory(
            Long leaveBalanceId,
            Pageable pageable
    ) {

        if (!leaveManageRepo.existsById(leaveBalanceId)) {
            throw new ResourceNotFoundException(
                    "Leave balance not found with id: "
                            + leaveBalanceId
            );
        }

        return historyRepo
                .findByLeaveManage_Id(
                        leaveBalanceId,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 6. Get history by leave year

    public Page<LeaveAdjustmentHistoryRes> getHistoryByYear(
            Integer leaveYear,
            Pageable pageable
    ) {

        if (leaveYear == null
                || leaveYear < 2000
                || leaveYear > 9999) {

            throw new BadRequestException(
                    "Invalid leave year"
            );
        }

        return historyRepo
                .findByLeaveManage_LeaveYear(
                        leaveYear,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 7. Get history by HR/Admin user

    public Page<LeaveAdjustmentHistoryRes> getHistoryByUser(
            Long userId,
            Pageable pageable
    ) {

        if (!userRepo.existsById(userId)) {
            throw new ResourceNotFoundException(
                    "User not found with id: " + userId
            );
        }

        return historyRepo
                .findByAdjustedBy_Id(
                        userId,
                        pageable
                )
                .map(this::convertToResponse);
    }

    // 8. Convert entity to response DTO

    private LeaveAdjustmentHistoryRes convertToResponse(
            LeaveAdjustmentHistory history
    ) {

        LeaveAdjustmentHistoryRes response =
                new LeaveAdjustmentHistoryRes();

        LeaveManage leaveManage = history.getLeaveManage();

        response.setId(history.getId());

        response.setLeaveBalanceId(leaveManage.getId());

        response.setEmployeeId(
                leaveManage.getEmployee().getId()
        );

        response.setLeaveType(leaveManage.getLeaveType());

        response.setLeaveYear(leaveManage.getLeaveYear());

        response.setPreviousTotalLeaves(
                history.getPreviousTotalLeaves()
        );

        response.setAdjustmentDays(
                history.getAdjustmentDays()
        );

        response.setNewTotalLeaves(
                history.getNewTotalLeaves()
        );

        response.setReason(history.getReason());

        response.setAdjustedById(
                history.getAdjustedBy().getId()
        );

        response.setAdjustedByEmail(
                history.getAdjustedBy().getEmail()
        );

        response.setCreatedDate(history.getCreatedDate());

        return response;
    }
}