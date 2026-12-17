package com.hrms_backend.Service;

import com.hrms_backend.DTO.LeavePolicyReq;
import com.hrms_backend.DTO.LeavePolicyRes;
import com.hrms_backend.Entity.LeavePolicy;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.LeavePolicyRepo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class LeavePolicyService {

    private final LeavePolicyRepo leavePolicyRepo;

    public LeavePolicyService(LeavePolicyRepo leavePolicyRepo) {
        this.leavePolicyRepo = leavePolicyRepo;
    }

    // Create leave policy

    @Transactional
    public LeavePolicyRes createLeavePolicy(
            LeavePolicyReq leavePolicyReq) {

        validatePolicy(leavePolicyReq);

        if (leavePolicyRepo.existsByLeaveTypeAndLeaveYear(
                leavePolicyReq.getLeaveType(),
                leavePolicyReq.getLeaveYear()
        )) {
            throw new ResourceConflictException(
                    "Leave policy already exists"
            );
        }

        LeavePolicy leavePolicy = new LeavePolicy();

        leavePolicy.setLeaveYear(
                leavePolicyReq.getLeaveYear()
        );

        leavePolicy.setLeaveType(
                leavePolicyReq.getLeaveType()
        );

        leavePolicy.setAnnualAllocation(
                leavePolicyReq.getAnnualAllocation()
        );

        leavePolicy.setCarryForwardAllowed(
                leavePolicyReq.getCarryForwardAllowed()
        );

        leavePolicy.setMaxCarryForward(
                leavePolicyReq.getMaxCarryForward()
        );

        return convertToResponse(
                leavePolicyRepo.saveAndFlush(leavePolicy)
        );
    }

    // Get all leave policies

    public Page<LeavePolicyRes> getAllLeavePolicies(
            Pageable pageable) {

        return leavePolicyRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // Get leave policy by ID

    public LeavePolicyRes getLeavePolicyById(Long id) {

        LeavePolicy leavePolicy = leavePolicyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave policy not found with id: " + id
                ));

        return convertToResponse(leavePolicy);
    }

    // Get leave policies by year

    public List<LeavePolicyRes> getLeavePolicyByLeaveYear(
            Integer leaveYear) {

        if (leaveYear == null
                || leaveYear < 2000
                || leaveYear > 9999) {

            throw new BadRequestException("Invalid leave year");
        }

        return leavePolicyRepo.findByLeaveYear(leaveYear)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Update leave policy

    @Transactional
    public LeavePolicyRes updateLeavePolicy(
            Long id,
            LeavePolicyReq leavePolicyReq) {

        LeavePolicy leavePolicy = leavePolicyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Leave policy not found with id: " + id
                ));

        validatePolicy(leavePolicyReq);

        if (leavePolicy.getLeaveType()
                != leavePolicyReq.getLeaveType()) {

            throw new BadRequestException(
                    "Leave type cannot be changed"
            );
        }

        if (!Objects.equals(
                leavePolicy.getLeaveYear(),
                leavePolicyReq.getLeaveYear()
        )) {
            throw new BadRequestException(
                    "Leave year cannot be changed"
            );
        }

        leavePolicy.setAnnualAllocation(
                leavePolicyReq.getAnnualAllocation()
        );

        leavePolicy.setCarryForwardAllowed(
                leavePolicyReq.getCarryForwardAllowed()
        );

        leavePolicy.setMaxCarryForward(
                leavePolicyReq.getMaxCarryForward()
        );

        return convertToResponse(
                leavePolicyRepo.saveAndFlush(leavePolicy)
        );
    }

    // Validate leave policy

    private void validatePolicy(
            LeavePolicyReq leavePolicyReq) {

        if (leavePolicyReq == null) {
            throw new BadRequestException(
                    "Leave policy request is required"
            );
        }

        if (leavePolicyReq.getLeaveType() == null) {
            throw new BadRequestException(
                    "Leave type is required"
            );
        }

        if (leavePolicyReq.getLeaveType() == LeaveType.UNPAID) {
            throw new BadRequestException(
                    "Cannot create allocation policy for unpaid leave"
            );
        }

        if (leavePolicyReq.getLeaveYear() == null
                || leavePolicyReq.getLeaveYear() < 2000
                || leavePolicyReq.getLeaveYear() > 9999) {

            throw new BadRequestException(
                    "Invalid leave year"
            );
        }

        if (leavePolicyReq.getAnnualAllocation() == null
                || leavePolicyReq.getAnnualAllocation() < 0) {

            throw new BadRequestException(
                    "Annual allocation must be zero or greater"
            );
        }

        if (leavePolicyReq.getCarryForwardAllowed() == null) {
            throw new BadRequestException(
                    "Carry forward status is required"
            );
        }

        if (leavePolicyReq.getMaxCarryForward() == null
                || leavePolicyReq.getMaxCarryForward() < 0) {

            throw new BadRequestException(
                    "Maximum carry forward must be zero or greater"
            );
        }

        if (!leavePolicyReq.getCarryForwardAllowed()
                && leavePolicyReq.getMaxCarryForward() != 0) {

            throw new BadRequestException(
                    "Maximum carry forward must be zero when disabled"
            );
        }
    }

    // Convert entity to response DTO

    private LeavePolicyRes convertToResponse(
            LeavePolicy leavePolicy) {

        LeavePolicyRes leavePolicyRes = new LeavePolicyRes();

        leavePolicyRes.setId(
                leavePolicy.getId()
        );

        leavePolicyRes.setLeaveYear(
                leavePolicy.getLeaveYear()
        );

        leavePolicyRes.setLeaveType(
                leavePolicy.getLeaveType()
        );

        leavePolicyRes.setAnnualAllocation(
                leavePolicy.getAnnualAllocation()
        );

        leavePolicyRes.setCarryForwardAllowed(
                leavePolicy.getCarryForwardAllowed()
        );

        leavePolicyRes.setMaxCarryForward(
                leavePolicy.getMaxCarryForward()
        );

        leavePolicyRes.setCreatedDate(
                leavePolicy.getCreatedDate()
        );

        leavePolicyRes.setUpdatedDate(
                leavePolicy.getUpdatedDate()
        );

        return leavePolicyRes;
    }
}