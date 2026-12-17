package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceDayContext;

import com.hrms_backend.Entity.*;

import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

@Service
public class DailyAttendanceService {

    private final AttendenceRepo attendenceRepo;

    private final EmployeeRepo employeeRepo;

    private final AttendanceDayResolverService dayResolver;

    private static final ZoneId ZONE_ID =
            ZoneId.of("Asia/Kolkata");

    public DailyAttendanceService(
            AttendenceRepo attendenceRepo,
            EmployeeRepo employeeRepo,
            AttendanceDayResolverService dayResolver
    ) {

        this.attendenceRepo = attendenceRepo;
        this.employeeRepo = employeeRepo;
        this.dayResolver = dayResolver;
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW,
            isolation = Isolation.READ_COMMITTED
    )
    public AttendanceGenerationResult generateAttendance(
            Long employeeId,
            LocalDate date
    ) {

        validateDate(date);

        // 1. Lock employee

        Employee employee = employeeRepo
                .findByIdForUpdate(employeeId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Employee not found"
                        ));

        if (!employee.canGenerateAttendance(date)) {
            return AttendanceGenerationResult.SKIPPED;
        }

        // 2. Resolve attendance day

        AttendanceDayContext context =
                dayResolver.resolveDay(employeeId, date);

        // 3. Find existing attendance

        Attendance attendance = attendenceRepo
                .findByEmployee_IdAndAttendanceDate(
                        employeeId,
                        date
                )
                .orElse(null);

        // 4. Generate attendance if missing

        if (attendance == null) {

            Attendance newAttendance = new Attendance();

            newAttendance.setEmployee(employee);

            newAttendance.setAttendanceDate(date);

            applySystemAttendance(
                    newAttendance,
                    context
            );

            attendenceRepo.saveAndFlush(newAttendance);

            return AttendanceGenerationResult.GENERATED;
        }

        // 5. Preserve actual attendance

        boolean actualAttendanceExists =
                attendance.getCheckIn() != null
                        || attendance.getCheckOut() != null;

        if (actualAttendanceExists) {

            // Missing check-out

            if (attendance.getCheckIn() != null
                    && attendance.getCheckOut() == null
                    && attendance.getStatus()
                    != AttendenceStatus.MISSING_CHECK_OUT) {

                attendance.setStatus(
                        AttendenceStatus.MISSING_CHECK_OUT
                );

                attendance.setWorkingMinutes(null);

                attendance.setOvertimeMinutes(null);

                attendenceRepo.saveAndFlush(attendance);

                return AttendanceGenerationResult.UPDATED;
            }

            // Never overwrite actual worked attendance

            return AttendanceGenerationResult.SKIPPED;
        }

        // 6. Reconcile previously generated attendance

        if (attendance.getRecordSource()
                != AttendanceRecordSource.SYSTEM_GENERATED) {

            return AttendanceGenerationResult.SKIPPED;
        }

        AttendenceStatus expectedStatus =
                determineSystemStatus(context);

        Leave expectedLeave =
                Boolean.TRUE.equals(
                        context.getChargeableLeaveDay()
                )
                        ? context.getApprovedLeave()
                        : null;

        boolean changed =
                attendance.getStatus() != expectedStatus

                        || attendance.getDayType()
                        != context.getDayType()

                        || !Objects.equals(
                        getLeaveId(attendance.getLeave()),
                        getLeaveId(expectedLeave)
                )

                        || !Objects.equals(
                        getHolidayId(attendance.getHoliday()),
                        getHolidayId(context.getHoliday())
                );

        if (!changed) {

            return AttendanceGenerationResult.SKIPPED;
        }

        applySystemAttendance(attendance, context);

        attendenceRepo.saveAndFlush(attendance);

        return AttendanceGenerationResult.UPDATED;
    }

    private void applySystemAttendance(
            Attendance attendance,
            AttendanceDayContext context
    ) {

        attendance.setEmployeeShift(
                context.getEmployeeShift()
        );

        attendance.setDayType(
                context.getDayType()
        );

        attendance.setHoliday(
                context.getHoliday()
        );

        attendance.setLeave(
                Boolean.TRUE.equals(
                        context.getChargeableLeaveDay()
                )
                        ? context.getApprovedLeave()
                        : null
        );

        attendance.setStatus(
                determineSystemStatus(context)
        );

        attendance.setRecordSource(
                AttendanceRecordSource.SYSTEM_GENERATED
        );

        attendance.setWorkingMinutes(0L);

        attendance.setLateMinutes(0L);

        attendance.setEarlyDepartureMinutes(0L);

        attendance.setOvertimeMinutes(0L);

        attendance.setLateArrival(false);

        attendance.setRemarks(
                "Automatically generated attendance"
        );
    }

    private AttendenceStatus determineSystemStatus(
            AttendanceDayContext context
    ) {

        if (Boolean.TRUE.equals(
                context.getChargeableLeaveDay()
        )) {

            return AttendenceStatus.ON_LEAVE;
        }

        if (context.getDayType()
                == AttendanceDayType.HOLIDAY) {

            return AttendenceStatus.HOLIDAY;
        }

        if (context.getDayType()
                == AttendanceDayType.WEEKLY_OFF) {

            return AttendenceStatus.WEEKLY_OFF;
        }

        return AttendenceStatus.ABSENT;
    }

    private Long getLeaveId(Leave leave) {

        return leave == null
                ? null
                : leave.getId();
    }

    private Long getHolidayId(Holiday holiday) {

        return holiday == null
                ? null
                : holiday.getId();
    }

    private void validateDate(LocalDate date) {

        if (date == null) {

            throw new BadRequestException(
                    "Attendance date is required"
            );
        }

        LocalDate today = LocalDate.now(ZONE_ID);

        if (!date.isBefore(today)) {

            throw new BadRequestException(
                    "Attendance generation is allowed only for past dates"
            );
        }
    }
}
