package com.hrms_backend.Service;

import com.hrms_backend.DTO.ShiftReq;
import com.hrms_backend.DTO.ShiftRes;

import com.hrms_backend.Entity.Shift;
import com.hrms_backend.Entity.AttendancePolicy;

import com.hrms_backend.Repository.ShiftRepo;
import com.hrms_backend.Repository.AttendancePolicyRepo;
import com.hrms_backend.Repository.EmployeeShiftRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Service
@Validated
@Transactional(readOnly = true)
public class ShiftService {

    private final ShiftRepo shiftRepo;
    private final AttendancePolicyRepo policyRepo;
    private final EmployeeShiftRepo employeeShiftRepo;

    public ShiftService(
            ShiftRepo shiftRepo,
            AttendancePolicyRepo policyRepo,
            EmployeeShiftRepo employeeShiftRepo
    ) {
        this.shiftRepo = shiftRepo;
        this.policyRepo = policyRepo;
        this.employeeShiftRepo = employeeShiftRepo;
    }

    // 1. Create shift

    @Transactional
    public ShiftRes createShift(@Valid ShiftReq request) {

        AttendancePolicy policy = findActivePolicy(
                request.getAttendancePolicyId()
        );

        validateShift(request, policy);

        if (shiftRepo.existsByNameIgnoreCase(
                request.getName().trim()
        )) {
            throw new ResourceConflictException(
                    "Shift name already exists"
            );
        }

        Shift shift = new Shift();

        updateFields(shift, request, policy);

        shift.setActive(true);

        return convertToResponse(
                shiftRepo.saveAndFlush(shift)
        );
    }

    // 2. Get all shifts

    public Page<ShiftRes> getAllShifts(Pageable pageable) {

        return shiftRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get shift by ID

    public ShiftRes getShiftById(Long id) {

        return convertToResponse(findShift(id));
    }

    // 4. Get active or inactive shifts

    public Page<ShiftRes> getShiftsByStatus(
            Boolean active,
            Pageable pageable
    ) {

        return shiftRepo.findByActive(active, pageable)
                .map(this::convertToResponse);
    }

    // 5. Update shift

    @Transactional
    public ShiftRes updateShift(
            Long id,
            @Valid ShiftReq request
    ) {

        Shift shift = findShift(id);

        if (employeeShiftRepo.existsByShift_Id(id)) {

            throw new ResourceConflictException(
                    "Shift is already assigned. Create a revised shift"
            );
        }

        AttendancePolicy policy = findActivePolicy(
                request.getAttendancePolicyId()
        );

        validateShift(request, policy);

        if (shiftRepo.existsByNameIgnoreCaseAndIdNot(
                request.getName().trim(),
                id
        )) {

            throw new ResourceConflictException(
                    "Shift name already exists"
            );
        }

        updateFields(shift, request, policy);

        return convertToResponse(
                shiftRepo.saveAndFlush(shift)
        );
    }

    // 6. Activate or deactivate shift

    @Transactional
    public ShiftRes changeStatus(Long id, Boolean active) {

        if (active == null) {
            throw new BadRequestException(
                    "Active status is required"
            );
        }

        Shift shift = findShift(id);

        if (active && !shift.getAttendancePolicy().getActive()) {

            throw new ResourceConflictException(
                    "Cannot activate shift with inactive policy"
            );
        }

        shift.setActive(active);

        return convertToResponse(
                shiftRepo.saveAndFlush(shift)
        );
    }

    private void validateShift(
            ShiftReq request,
            AttendancePolicy policy
    ) {

        if (!request.getEndTime()
                .isAfter(request.getStartTime())) {

            throw new BadRequestException(
                    "Shift end time must be after start time"
            );
        }

        long duration = Duration.between(
                request.getStartTime(),
                request.getEndTime()
        ).toMinutes();

        if (request.getBreakMinutes() >= duration) {

            throw new BadRequestException(
                    "Break duration must be less than shift duration"
            );
        }

        long scheduledWorkingMinutes =
                duration - request.getBreakMinutes();

        if (policy.getMinimumFullDayMinutes()
                > scheduledWorkingMinutes) {

            throw new BadRequestException(
                    "Full-day requirement exceeds scheduled working duration"
            );
        }

        if (policy.getLateGraceMinutes() >= duration) {

            throw new BadRequestException(
                    "Grace period must be less than shift duration"
            );
        }
    }

    private Shift findShift(Long id) {

        return shiftRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Shift not found"
                        ));
    }

    private AttendancePolicy findActivePolicy(Long id) {

        AttendancePolicy policy = policyRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Attendance policy not found"
                        ));

        if (!Boolean.TRUE.equals(policy.getActive())) {

            throw new ResourceConflictException(
                    "Attendance policy is inactive"
            );
        }

        return policy;
    }

    private void updateFields(
            Shift shift,
            ShiftReq request,
            AttendancePolicy policy
    ) {

        shift.setName(request.getName().trim());

        shift.setDescription(
                request.getDescription()
        );

        shift.setStartTime(request.getStartTime());

        shift.setEndTime(request.getEndTime());

        shift.setBreakMinutes(
                request.getBreakMinutes()
        );

        shift.setAttendancePolicy(policy);
    }

    private ShiftRes convertToResponse(Shift shift) {

        ShiftRes response = new ShiftRes();

        response.setId(shift.getId());
        response.setName(shift.getName());
        response.setDescription(shift.getDescription());
        response.setStartTime(shift.getStartTime());
        response.setEndTime(shift.getEndTime());
        response.setBreakMinutes(shift.getBreakMinutes());

        long scheduledMinutes = Duration.between(
                shift.getStartTime(),
                shift.getEndTime()
        ).toMinutes() - shift.getBreakMinutes();

        response.setScheduledWorkingMinutes(
                scheduledMinutes
        );

        response.setAttendancePolicyId(
                shift.getAttendancePolicy().getId()
        );

        response.setAttendancePolicyName(
                shift.getAttendancePolicy().getName()
        );

        response.setActive(shift.getActive());
        response.setCreatedDate(shift.getCreatedDate());
        response.setUpdatedDate(shift.getUpdatedDate());

        return response;
    }
}