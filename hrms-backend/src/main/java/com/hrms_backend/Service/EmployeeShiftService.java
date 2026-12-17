package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeShiftReq;
import com.hrms_backend.DTO.EmployeeShiftRes;

import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.EmployeeShift;
import com.hrms_backend.Entity.Shift;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Entity.Role;

import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.EmployeeShiftRepo;
import com.hrms_backend.Repository.ShiftRepo;
import com.hrms_backend.Repository.UserRepository;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
@Validated
@Transactional(readOnly = true)
public class EmployeeShiftService {

    private final EmployeeShiftRepo employeeShiftRepo;
    private final EmployeeRepo employeeRepo;
    private final ShiftRepo shiftRepo;
    private final UserRepository userRepo;

    private static final ZoneId ZONE_ID =
            ZoneId.of("Asia/Kolkata");

    public EmployeeShiftService(
            EmployeeShiftRepo employeeShiftRepo,
            EmployeeRepo employeeRepo,
            ShiftRepo shiftRepo,
            UserRepository userRepo
    ) {
        this.employeeShiftRepo = employeeShiftRepo;
        this.employeeRepo = employeeRepo;
        this.shiftRepo = shiftRepo;
        this.userRepo = userRepo;
    }

    // 1. Assign shift to employee

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeShiftRes assignShift(
            @Valid EmployeeShiftReq request,
            String email
    ) {

        User assignedBy = getAuthorizedUser(email);

        Employee employee = employeeRepo
                .findByIdForUpdate(request.getEmployeeId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee not found"
                        ));

        if (!Boolean.TRUE.equals(
                employee.getUser().getEnabled()
        )) {
            throw new ResourceConflictException(
                    "Cannot assign shift to inactive employee"
            );
        }

        Shift shift = shiftRepo.findById(
                request.getShiftId()
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "Shift not found"
                ));

        if (!Boolean.TRUE.equals(shift.getActive())
                || !Boolean.TRUE.equals(
                shift.getAttendancePolicy().getActive()
        )) {

            throw new ResourceConflictException(
                    "Shift or attendance policy is inactive"
            );
        }

        validateDates(
                request.getEffectiveFrom(),
                request.getEffectiveTo()
        );

        if (request.getEffectiveFrom().isBefore(getToday())) {

            throw new BadRequestException(
                    "New shift assignment cannot start in the past"
            );
        }

        LocalDate endDate =
                request.getEffectiveTo() == null
                        ? LocalDate.of(9999, 12, 31)
                        : request.getEffectiveTo();

        long overlappingAssignments =
                employeeShiftRepo.countOverlappingAssignments(
                        employee.getId(),
                        request.getEffectiveFrom(),
                        endDate
                );

        if (overlappingAssignments > 0) {

            throw new ResourceConflictException(
                    "Employee already has an overlapping shift assignment"
            );
        }

        EmployeeShift employeeShift = new EmployeeShift();

        employeeShift.setEmployee(employee);

        employeeShift.setShift(shift);

        employeeShift.setEffectiveFrom(
                request.getEffectiveFrom()
        );

        employeeShift.setEffectiveTo(
                request.getEffectiveTo()
        );

        employeeShift.setAssignedBy(assignedBy);

        return convertToResponse(
                employeeShiftRepo.saveAndFlush(employeeShift)
        );
    }

    // 2. Get all assignments

    public Page<EmployeeShiftRes> getAllAssignments(
            Pageable pageable
    ) {

        return employeeShiftRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    // 3. Get assignment by ID

    public EmployeeShiftRes getAssignmentById(Long id) {

        return convertToResponse(findAssignment(id));
    }

    // 4. Get employee shift history

    public Page<EmployeeShiftRes> getEmployeeAssignments(
            Long employeeId,
            Pageable pageable
    ) {

        if (!employeeRepo.existsById(employeeId)) {

            throw new ResourceNotFoundException(
                    "Employee not found"
            );
        }

        return employeeShiftRepo
                .findByEmployee_Id(employeeId, pageable)
                .map(this::convertToResponse);
    }

    // 5. Get employees assigned to a shift

    public Page<EmployeeShiftRes> getAssignmentsByShift(
            Long shiftId,
            Pageable pageable
    ) {

        if (!shiftRepo.existsById(shiftId)) {

            throw new ResourceNotFoundException(
                    "Shift not found"
            );
        }

        return employeeShiftRepo
                .findByShift_Id(shiftId, pageable)
                .map(this::convertToResponse);
    }

    // 6. Get employee shift for a particular date

    public EmployeeShiftRes getEmployeeShiftByDate(
            Long employeeId,
            LocalDate date
    ) {

        return convertToResponse(
                resolveEmployeeShift(employeeId, date)
        );
    }

    // 7. Employee gets own shift

    public EmployeeShiftRes getMyShift(
            String email,
            LocalDate date
    ) {

        Employee employee = getLoggedInEmployee(email);

        return convertToResponse(
                resolveEmployeeShift(employee.getId(), date)
        );
    }

    // 8. Employee gets own shift history

    public Page<EmployeeShiftRes> getMyShiftHistory(
            String email,
            Pageable pageable
    ) {

        Employee employee = getLoggedInEmployee(email);

        return employeeShiftRepo
                .findByEmployee_Id(employee.getId(), pageable)
                .map(this::convertToResponse);
    }

    // 9. Close existing shift assignment

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeShiftRes endAssignment(
            Long id,
            LocalDate effectiveTo,
            String email
    ) {

        getAuthorizedUser(email);

        EmployeeShift assignment = findAssignment(id);

        employeeRepo.findByIdForUpdate(
                assignment.getEmployee().getId()
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "Employee not found"
                ));

        if (effectiveTo == null) {

            throw new BadRequestException(
                    "Effective end date is required"
            );
        }

        validateDates(
                assignment.getEffectiveFrom(),
                effectiveTo
        );

        if (effectiveTo.isBefore(getToday())) {

            throw new BadRequestException(
                    "Assignment cannot be ended retrospectively"
            );
        }

        if (assignment.getEffectiveTo() != null
                && effectiveTo.isAfter(
                assignment.getEffectiveTo()
        )) {

            throw new BadRequestException(
                    "Existing assignment cannot be extended"
            );
        }

        assignment.setEffectiveTo(effectiveTo);

        return convertToResponse(
                employeeShiftRepo.saveAndFlush(assignment)
        );
    }

    // 10. Internal shift resolver

    public EmployeeShift resolveEmployeeShift(
            Long employeeId,
            LocalDate date
    ) {

        if (date == null) {

            throw new BadRequestException(
                    "Shift date is required"
            );
        }

        return employeeShiftRepo
                .findEffectiveShift(employeeId, date)
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "No shift assigned for date: " + date
                        ));
    }

    private EmployeeShift findAssignment(Long id) {

        return employeeShiftRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee shift assignment not found"
                        ));
    }

    private Employee getLoggedInEmployee(String email) {

        return employeeRepo.findByUser_Email(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee profile not found"
                        ));
    }

    private User getAuthorizedUser(String email) {

        User user = userRepo.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User not found"
                        ));

        if (!Boolean.TRUE.equals(user.getEnabled())
                || (user.getRole() != Role.HR
                && user.getRole() != Role.ADMIN)) {

            throw new AccessDeniedException(
                    "Only HR or Admin can manage shift assignments"
            );
        }

        return user;
    }

    private void validateDates(
            LocalDate startDate,
            LocalDate endDate
    ) {

        if (startDate == null) {

            throw new BadRequestException(
                    "Effective start date is required"
            );
        }

        if (endDate != null
                && endDate.isBefore(startDate)) {

            throw new BadRequestException(
                    "Effective end date cannot be before start date"
            );
        }

        if (startDate.getYear() > 9999
                || (endDate != null
                && endDate.getYear() > 9999)) {

            throw new BadRequestException(
                    "Invalid assignment year"
            );
        }
    }

    private LocalDate getToday() {

        return LocalDate.now(ZONE_ID);
    }

    private EmployeeShiftRes convertToResponse(
            EmployeeShift assignment
    ) {

        EmployeeShiftRes response =
                new EmployeeShiftRes();

        response.setId(assignment.getId());

        response.setEmployeeId(
                assignment.getEmployee().getId()
        );

        response.setEmployeeName(
                assignment.getEmployee().getUser().getName()
        );

        response.setShiftId(
                assignment.getShift().getId()
        );

        response.setShiftName(
                assignment.getShift().getName()
        );

        response.setShiftStartTime(
                assignment.getShift().getStartTime()
        );

        response.setShiftEndTime(
                assignment.getShift().getEndTime()
        );

        response.setEffectiveFrom(
                assignment.getEffectiveFrom()
        );

        response.setEffectiveTo(
                assignment.getEffectiveTo()
        );

        response.setAssignedById(
                assignment.getAssignedBy().getId()
        );

        response.setAssignedByName(
                assignment.getAssignedBy().getName()
        );

        response.setCreatedDate(
                assignment.getCreatedDate()
        );

        response.setUpdatedDate(
                assignment.getUpdatedDate()
        );

        return response;
    }
}