package com.hrms_backend.Service;

import com.hrms_backend.DTO.WorkPolicyReq;
import com.hrms_backend.DTO.WorkPolicyRes;
import com.hrms_backend.Entity.WorkPolicy;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.WorkPolicyRepo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class WorkPolicyService {

    private final WorkPolicyRepo workPolicyRepo;

    public WorkPolicyService(WorkPolicyRepo workPolicyRepo) {
        this.workPolicyRepo = workPolicyRepo;
    }

    // 1. Create Work Policy

    @Transactional
    public WorkPolicyRes createWorkPolicy(WorkPolicyReq req) {

        validatePolicy(req);

        if (workPolicyRepo.existsByLeaveYear(req.getLeaveYear())) {
            throw new ResourceConflictException(
                    "Work policy already exists for this year"
            );
        }

        WorkPolicy workPolicy = new WorkPolicy();

        workPolicy.setLeaveYear(req.getLeaveYear());

        workPolicy.setWeeklyOffDays(
                new HashSet<>(req.getWeeklyOffDays())
        );

        workPolicy.setExcludeHolidays(req.getExcludeHolidays());

        workPolicy.setExcludeWeeklyOffs(req.getExcludeWeeklyOffs());

        return convertToResponse(
                workPolicyRepo.saveAndFlush(workPolicy)
        );
    }

    // 2. Get All Work Policies

    public Page<WorkPolicyRes> getAllWorkPolicies(Pageable pageable) {

        return workPolicyRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get Work Policy By ID

    public WorkPolicyRes getWorkPolicyById(Long id) {

        WorkPolicy workPolicy = workPolicyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Work policy not found with id: " + id
                ));

        return convertToResponse(workPolicy);
    }

    // 4. Get Work Policy By Leave Year

    public WorkPolicyRes getWorkPolicyByLeaveYear(Integer leaveYear) {

        if (leaveYear == null
                || leaveYear < 2000
                || leaveYear > 9999) {

            throw new BadRequestException("Invalid leave year");
        }

        WorkPolicy workPolicy = workPolicyRepo.findByLeaveYear(leaveYear)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Work policy not found for year: " + leaveYear
                ));

        return convertToResponse(workPolicy);
    }

    // 5. Update Work Policy

    @Transactional
    public WorkPolicyRes updateWorkPolicy(Long id, WorkPolicyReq req) {

        WorkPolicy workPolicy = workPolicyRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Work policy not found with id: " + id
                ));

        validatePolicy(req);

        if (!Objects.equals(
                workPolicy.getLeaveYear(),
                req.getLeaveYear()
        )) {
            throw new BadRequestException(
                    "Leave year cannot be changed"
            );
        }

        if (!workPolicy.getWeeklyOffDays()
                .equals(req.getWeeklyOffDays())) {

            workPolicy.getWeeklyOffDays().clear();

            workPolicy.getWeeklyOffDays()
                    .addAll(req.getWeeklyOffDays());
        }

        workPolicy.setExcludeHolidays(req.getExcludeHolidays());

        workPolicy.setExcludeWeeklyOffs(req.getExcludeWeeklyOffs());

        return convertToResponse(
                workPolicyRepo.saveAndFlush(workPolicy)
        );
    }

    // 6. Validate Work Policy

    private void validatePolicy(WorkPolicyReq req) {

        if (req == null) {
            throw new BadRequestException(
                    "Work policy request is required"
            );
        }

        if (req.getLeaveYear() == null
                || req.getLeaveYear() < 2000
                || req.getLeaveYear() > 9999) {

            throw new BadRequestException("Invalid leave year");
        }

        if (req.getWeeklyOffDays() == null) {
            throw new BadRequestException(
                    "Weekly off days are required"
            );
        }

        if (req.getWeeklyOffDays().size() > 6) {
            throw new BadRequestException(
                    "At least one working day is required"
            );
        }

        if (req.getWeeklyOffDays()
                .stream()
                .anyMatch(Objects::isNull)) {

            throw new BadRequestException(
                    "Weekly off days cannot contain null"
            );
        }

        if (req.getExcludeHolidays() == null) {
            throw new BadRequestException(
                    "Exclude holidays status is required"
            );
        }

        if (req.getExcludeWeeklyOffs() == null) {
            throw new BadRequestException(
                    "Exclude weekly offs status is required"
            );
        }
    }

    // 7. Convert Entity To Response DTO

    private WorkPolicyRes convertToResponse(WorkPolicy workPolicy) {

        WorkPolicyRes response = new WorkPolicyRes();

        response.setId(workPolicy.getId());

        response.setLeaveYear(workPolicy.getLeaveYear());

        response.setWeeklyOffDays(
                new HashSet<>(workPolicy.getWeeklyOffDays())
        );

        response.setExcludeHolidays(
                workPolicy.getExcludeHolidays()
        );

        response.setExcludeWeeklyOffs(
                workPolicy.getExcludeWeeklyOffs()
        );

        response.setCreatedDate(workPolicy.getCreatedDate());

        response.setUpdatedDate(workPolicy.getUpdatedDate());

        return response;
    }
}