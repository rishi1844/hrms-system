package com.hrms_backend.Service;

import com.hrms_backend.DTO.CheckInReq;
import com.hrms_backend.DTO.CheckInRes;

import com.hrms_backend.Entity.Attendance;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.Employee;

import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Entity.EmployeeShift;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.hrms_backend.DTO.AttendanceDayContext;
import com.hrms_backend.Entity.AttendanceRecordSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@Transactional(readOnly = true)
public class AttendenceService {

    private final AttendenceRepo attendenceRepo;
    private final EmployeeRepo employeeRepo;
    private final EmployeeShiftService employeeShiftService;
    private final AttendanceDayResolverService dayResolver;

    private final AttendanceProcessingService attendanceProcessingService;
    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Kolkata");

    public AttendenceService(
            AttendenceRepo attendenceRepo,
            EmployeeRepo employeeRepo,
            EmployeeShiftService employeeShiftService,
            AttendanceProcessingService attendanceProcessingService,
            AttendanceDayResolverService dayResolver
    ) {

        this.attendenceRepo = attendenceRepo;

        this.employeeRepo = employeeRepo;

        this.employeeShiftService = employeeShiftService;

        this.attendanceProcessingService =
                attendanceProcessingService;

        this.dayResolver = dayResolver;
    }

    // 1. Employee check-in

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInRes checkIn(
            String email,
            CheckInReq request
    ) {

        Employee employee = lockLoggedInEmployee(email);

        if (request == null) {

            throw new BadRequestException(
                    "Check-in request is required"
            );
        }

        if (request.getRemark() != null
                && request.getRemark().length() > 255) {

            throw new BadRequestException(
                    "Remark cannot exceed 255 characters"
            );
        }

        LocalDateTime now = LocalDateTime.now(ZONE_ID);

        LocalDate today = now.toLocalDate();
        validateActiveEmployee(employee, today);

        AttendanceDayContext context =
                dayResolver.resolveDay(
                        employee.getId(),
                        today
                );

        // Prevent check-in on approved chargeable leave

        if (Boolean.TRUE.equals(
                context.getChargeableLeaveDay()
        )) {

            throw new ResourceConflictException(
                    "Cannot check in on an approved leave day"
            );
        }

        // Prevent duplicate attendance

        if (attendenceRepo
                .existsByEmployee_IdAndAttendanceDate(
                        employee.getId(),
                        today
                )) {

            throw new ResourceConflictException(
                    "Attendance already marked for today"
            );
        }

        Attendance attendance = new Attendance();

        attendance.setEmployee(employee);

        attendance.setEmployeeShift(
                context.getEmployeeShift()
        );

        attendance.setAttendanceDate(today);

        attendance.setDayType(
                context.getDayType()
        );

        attendance.setHoliday(
                context.getHoliday()
        );

        attendance.setCheckIn(now);

        attendance.setStatus(
                AttendenceStatus.IN_PROGRESS
        );

        attendance.setRecordSource(
                AttendanceRecordSource.MANUAL_CHECK_IN
        );

        attendance.setRemarks(
                request.getRemark()
        );

        return convertToResponse(
                attendenceRepo.saveAndFlush(attendance)
        );
    }

    // 2. Employee check-out
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CheckInRes checkOut(String email) {

        Employee employee = lockLoggedInEmployee(email);

        LocalDateTime now = LocalDateTime.now(ZONE_ID);

        LocalDate today = now.toLocalDate();
        validateActiveEmployee(employee, today);

        Attendance attendance = attendenceRepo
                .findByEmployee_IdAndAttendanceDate(
                        employee.getId(),
                        today
                )
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Today's attendance not found"
                        ));

        if (attendance.getCheckIn() == null) {

            throw new ResourceConflictException(
                    "Employee has not checked in"
            );
        }

        if (attendance.getCheckOut() != null) {

            throw new ResourceConflictException(
                    "Employee has already checked out"
            );
        }

        if (!now.isAfter(attendance.getCheckIn())) {

            throw new ResourceConflictException(
                    "Check-out must be after check-in"
            );
        }

        attendance.setCheckOut(now);

        attendanceProcessingService.processAttendance(
                attendance
        );

        return convertToResponse(
                attendenceRepo.saveAndFlush(attendance)
        );
    }
    // 3. Get own attendance

    public Page<CheckInRes> getMyAttendance(String email, Pageable pageable) {

        Employee employee = getLoggedInEmployee(email);

        return attendenceRepo.findByEmployee_Id(employee.getId(), pageable).map(this::convertToResponse);
    }

    // 4. Get all attendance

    public Page<CheckInRes> getAllAttendance(Pageable pageable) {

        return attendenceRepo.findAll(pageable).map(this::convertToResponse);
    }

    // 5. Get attendance by date

    public Page<CheckInRes> getAttendanceByDate(LocalDate date, Pageable pageable) {

        if (date == null) {
            throw new BadRequestException("Attendance date is required");
        }

        return attendenceRepo.findByAttendanceDate(date, pageable).map(this::convertToResponse);
    }

    // 6. Get logged-in employee

    private Employee getLoggedInEmployee(String email) {

        return employeeRepo.findByUser_Email(email).orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    // 7. Lock employee

    private Employee lockLoggedInEmployee(String email) {
        Long employeeId = employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));

        return employeeRepo.findByIdForUpdate(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    // 8. Validate active employee

    private void validateActiveEmployee(Employee employee, LocalDate date) {

        if (!Boolean.TRUE.equals(employee.getUser().getEnabled())) {

            throw new ResourceConflictException("Inactive employee cannot mark attendance");
        }
        if (!employee.includesEmploymentDates(date, date)) {
            throw new ResourceConflictException("Attendance date is outside the employment period");
        }
    }

    // 9. Convert entity to response DTO

    private CheckInRes convertToResponse(
            Attendance attendance
    ) {

        CheckInRes response = new CheckInRes();

        response.setId(attendance.getId());

        response.setEmployeeId(
                attendance.getEmployee().getId()
        );

        response.setEmployeeName(
                attendance.getEmployee().getUser().getName()
        );

        if (attendance.getEmployeeShift() != null) {

            response.setShiftId(
                    attendance.getEmployeeShift()
                            .getShift()
                            .getId()
            );

            response.setShiftName(
                    attendance.getEmployeeShift()
                            .getShift()
                            .getName()
            );
        }

        response.setAttendanceDate(
                attendance.getAttendanceDate()
        );

        response.setCheckIn(attendance.getCheckIn());

        response.setCheckOut(attendance.getCheckOut());

        response.setStatus(attendance.getStatus());

        response.setWorkingMinutes(
                attendance.getWorkingMinutes()
        );

        response.setLateMinutes(
                attendance.getLateMinutes()
        );

        response.setEarlyDepartureMinutes(
                attendance.getEarlyDepartureMinutes()
        );

        response.setOvertimeMinutes(
                attendance.getOvertimeMinutes()
        );

        response.setLateArrival(
                attendance.getLateArrival()
        );

        response.setDayType(
                attendance.getDayType()
        );

        response.setRecordSource(
                attendance.getRecordSource()
        );

        if (attendance.getLeave() != null) {

            response.setLeaveId(
                    attendance.getLeave().getId()
            );

            response.setLeaveType(
                    attendance.getLeave().getLeaveType()
            );
        }

        if (attendance.getHoliday() != null) {

            response.setHolidayId(
                    attendance.getHoliday().getId()
            );

            response.setHolidayName(
                    attendance.getHoliday().getName()
            );
        }

        response.setRemark(attendance.getRemarks());

        return response;
    }
}
