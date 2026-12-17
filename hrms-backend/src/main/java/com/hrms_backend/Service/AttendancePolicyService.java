package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceDayContext;
import com.hrms_backend.DTO.AttendancePolicyReq;
import com.hrms_backend.DTO.AttendancePolicyRes;

import com.hrms_backend.Entity.*;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import com.hrms_backend.Repository.*;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDate;

@Service
@Validated
@Transactional(readOnly = true)
public class AttendancePolicyService {

    private final AttendancePolicyRepo policyRepo;
    private final ShiftRepo shiftRepo;

    public AttendancePolicyService(
            AttendancePolicyRepo policyRepo,
            ShiftRepo shiftRepo
    ) {
        this.policyRepo = policyRepo;
        this.shiftRepo = shiftRepo;
    }

    // 1. Create policy

    @Transactional
    public AttendancePolicyRes createPolicy(
            @Valid AttendancePolicyReq request
    ) {

        validatePolicy(request);

        if (policyRepo.existsByNameIgnoreCase(
                request.getName().trim()
        )) {
            throw new ResourceConflictException(
                    "Attendance policy already exists"
            );
        }

        AttendancePolicy policy = new AttendancePolicy();

        updateFields(policy, request);

        policy.setActive(true);

        return convertToResponse(
                policyRepo.saveAndFlush(policy)
        );
    }

    // 2. Get all policies

    public Page<AttendancePolicyRes> getAllPolicies(
            Pageable pageable
    ) {

        return policyRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get policy by ID

    public AttendancePolicyRes getPolicyById(Long id) {

        return convertToResponse(findPolicy(id));
    }

    // 4. Filter by active status

    public Page<AttendancePolicyRes> getPoliciesByStatus(
            Boolean active,
            Pageable pageable
    ) {

        return policyRepo.findByActive(active, pageable)
                .map(this::convertToResponse);
    }

    // 5. Update policy

    @Transactional
    public AttendancePolicyRes updatePolicy(
            Long id,
            @Valid AttendancePolicyReq request
    ) {

        AttendancePolicy policy = findPolicy(id);

        validatePolicy(request);

        if (shiftRepo.existsByAttendancePolicy_Id(id)) {
            throw new ResourceConflictException(
                    "Policy is already in use. Create a revised policy"
            );
        }

        if (policyRepo.existsByNameIgnoreCaseAndIdNot(
                request.getName().trim(),
                id
        )) {
            throw new ResourceConflictException(
                    "Attendance policy name already exists"
            );
        }

        updateFields(policy, request);

        return convertToResponse(
                policyRepo.saveAndFlush(policy)
        );
    }

    // 6. Activate or deactivate policy

    @Transactional
    public AttendancePolicyRes changeStatus(
            Long id,
            Boolean active
    ) {

        if (active == null) {
            throw new BadRequestException(
                    "Active status is required"
            );
        }

        AttendancePolicy policy = findPolicy(id);

        policy.setActive(active);

        return convertToResponse(
                policyRepo.saveAndFlush(policy)
        );
    }

    private void validatePolicy(
            AttendancePolicyReq request
    ) {

        if (request.getMinimumHalfDayMinutes()
                >= request.getMinimumFullDayMinutes()) {

            throw new BadRequestException(
                    "Half-day minutes must be less than full-day minutes"
            );
        }

        if (!request.getOvertimeAllowed()
                && request.getMinimumOvertimeMinutes() != 0) {

            throw new BadRequestException(
                    "Minimum overtime must be zero when overtime is disabled"
            );
        }
    }

    private AttendancePolicy findPolicy(Long id) {

        return policyRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Attendance policy not found"
                        ));
    }

    private void updateFields(
            AttendancePolicy policy,
            AttendancePolicyReq request
    ) {

        policy.setName(request.getName().trim());

        policy.setLateGraceMinutes(
                request.getLateGraceMinutes()
        );

        policy.setMinimumFullDayMinutes(
                request.getMinimumFullDayMinutes()
        );

        policy.setMinimumHalfDayMinutes(
                request.getMinimumHalfDayMinutes()
        );

        policy.setOvertimeAllowed(
                request.getOvertimeAllowed()
        );

        policy.setMinimumOvertimeMinutes(
                request.getMinimumOvertimeMinutes()
        );
    }

    private AttendancePolicyRes convertToResponse(
            AttendancePolicy policy
    ) {

        AttendancePolicyRes response =
                new AttendancePolicyRes();

        response.setId(policy.getId());
        response.setName(policy.getName());

        response.setLateGraceMinutes(
                policy.getLateGraceMinutes()
        );

        response.setMinimumFullDayMinutes(
                policy.getMinimumFullDayMinutes()
        );

        response.setMinimumHalfDayMinutes(
                policy.getMinimumHalfDayMinutes()
        );

        response.setOvertimeAllowed(
                policy.getOvertimeAllowed()
        );

        response.setMinimumOvertimeMinutes(
                policy.getMinimumOvertimeMinutes()
        );

        response.setActive(policy.getActive());
        response.setCreatedDate(policy.getCreatedDate());
        response.setUpdatedDate(policy.getUpdatedDate());

        return response;
    }

    @Service
    @Transactional(readOnly = true)
    public static class AttendanceDayResolverService {

        private final EmployeeShiftRepo employeeShiftRepo;

        private final HolidayRepo holidayRepo;

        private final LeaveRepo leaveRepo;

        private final WorkPolicyRepo workPolicyRepo;

        public AttendanceDayResolverService(
                EmployeeShiftRepo employeeShiftRepo,
                HolidayRepo holidayRepo,
                LeaveRepo leaveRepo,
                WorkPolicyRepo workPolicyRepo
        ) {

            this.employeeShiftRepo = employeeShiftRepo;
            this.holidayRepo = holidayRepo;
            this.leaveRepo = leaveRepo;
            this.workPolicyRepo = workPolicyRepo;
        }

        public AttendanceDayContext resolveDay(
                Long employeeId,
                LocalDate date
        ) {

            if (employeeId == null || date == null) {

                throw new BadRequestException(
                        "Employee ID and attendance date are required"
                );
            }

            // 1. Find employee's effective shift

            EmployeeShift employeeShift = employeeShiftRepo
                    .findEffectiveShift(employeeId, date)
                    .orElseThrow(() ->
                            new ResourceConflictException(
                                    "No shift assigned for date: " + date
                            ));

            // 2. Find yearly work policy

            WorkPolicy workPolicy = workPolicyRepo
                    .findByLeaveYear(date.getYear())
                    .orElseThrow(() ->
                            new ResourceConflictException(
                                    "Work policy not configured for year: "
                                            + date.getYear()
                            ));

            // 3. Find company holiday

            Holiday holiday = holidayRepo
                    .findByHolidayDate(date)
                    .filter(h ->
                            h.getType() != HolidayType.OPTIONAL
                    )
                    .orElse(null);

            // 4. Check weekly off

            boolean weeklyOff = workPolicy
                    .getWeeklyOffDays()
                    .contains(date.getDayOfWeek());

            // 5. Find approved leave

            Leave approvedLeave = leaveRepo
                    .findEmployeeLeaveForDate(
                            employeeId,
                            LeaveStatus.APPROVED,
                            date
                    )
                    .orElse(null);

            // 6. Resolve calendar day type

            AttendanceDayType dayType;

            if (holiday != null) {

                dayType = AttendanceDayType.HOLIDAY;

            } else if (weeklyOff) {

                dayType = AttendanceDayType.WEEKLY_OFF;

            } else {

                dayType = AttendanceDayType.WORKING_DAY;
            }

            // 7. Check whether leave is chargeable on this date

            boolean excludedHoliday =
                    holiday != null
                            && Boolean.TRUE.equals(
                            workPolicy.getExcludeHolidays()
                    );

            boolean excludedWeeklyOff =
                    weeklyOff
                            && Boolean.TRUE.equals(
                            workPolicy.getExcludeWeeklyOffs()
                    );

            boolean chargeableLeaveDay =
                    approvedLeave != null
                            && !excludedHoliday
                            && !excludedWeeklyOff;

            // 8. Prepare internal response

            AttendanceDayContext context =
                    new AttendanceDayContext();

            context.setEmployeeShift(employeeShift);

            context.setDayType(dayType);

            context.setHoliday(holiday);

            context.setWeeklyOff(weeklyOff);

            context.setApprovedLeave(approvedLeave);

            context.setChargeableLeaveDay(
                    chargeableLeaveDay
            );

            return context;
        }
    }
}