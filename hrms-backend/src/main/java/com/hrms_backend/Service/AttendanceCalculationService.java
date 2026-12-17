package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceCalculationRes;

import com.hrms_backend.Entity.AttendancePolicy;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.EmployeeShift;
import com.hrms_backend.Entity.Shift;

import com.hrms_backend.Exception.BadRequestException;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class AttendanceCalculationService {

    public AttendanceCalculationRes calculateAttendance(
            EmployeeShift employeeShift,
            LocalDate attendanceDate,
            LocalDateTime checkIn,
            LocalDateTime checkOut
    ) {

        validateTimings(
                attendanceDate,
                checkIn,
                checkOut
        );

        Shift shift = employeeShift.getShift();

        AttendancePolicy policy =
                shift.getAttendancePolicy();

        LocalDateTime shiftStart =
                attendanceDate.atTime(shift.getStartTime());

        LocalDateTime shiftEnd =
                attendanceDate.atTime(shift.getEndTime());

        // 1. Calculate gross working duration

        long grossMinutes = Duration.between(
                checkIn,
                checkOut
        ).toMinutes();

        // 2. Deduct configured break

        long workingMinutes = Math.max(
                0,
                grossMinutes - shift.getBreakMinutes()
        );

        // 3. Calculate late arrival

        long lateMinutes = Math.max(
                0,
                Duration.between(
                        shiftStart,
                        checkIn
                ).toMinutes()
        );

        boolean lateArrival = checkIn.isAfter(
                shiftStart.plusMinutes(
                        policy.getLateGraceMinutes()
                )
        );

        // 4. Calculate early departure

        long earlyDepartureMinutes = Math.max(
                0,
                Duration.between(
                        checkOut,
                        shiftEnd
                ).toMinutes()
        );

        // 5. Calculate overtime

        long overtimeMinutes = 0;

        if (Boolean.TRUE.equals(
                policy.getOvertimeAllowed()
        )) {

            LocalDateTime overtimeStart =
                    checkIn.isAfter(shiftEnd)
                            ? checkIn
                            : shiftEnd;

            long extraMinutes = Math.max(
                    0,
                    Duration.between(
                            overtimeStart,
                            checkOut
                    ).toMinutes()
            );

            if (extraMinutes
                    >= policy.getMinimumOvertimeMinutes()) {

                overtimeMinutes = extraMinutes;
            }
        }

        // 6. Determine attendance status

        AttendenceStatus status = determineStatus(
                workingMinutes,
                lateArrival,
                policy
        );

        // 7. Prepare calculation response

        AttendanceCalculationRes response =
                new AttendanceCalculationRes();

        response.setWorkingMinutes(workingMinutes);

        response.setLateMinutes(lateMinutes);

        response.setLateArrival(lateArrival);

        response.setEarlyDepartureMinutes(
                earlyDepartureMinutes
        );

        response.setOvertimeMinutes(overtimeMinutes);

        response.setStatus(status);

        return response;
    }

    private AttendenceStatus determineStatus(
            long workingMinutes,
            boolean lateArrival,
            AttendancePolicy policy
    ) {

        if (workingMinutes
                < policy.getMinimumHalfDayMinutes()) {

            return AttendenceStatus.ABSENT;
        }

        if (workingMinutes
                < policy.getMinimumFullDayMinutes()) {

            return AttendenceStatus.HALF_DAY;
        }

        if (lateArrival) {

            return AttendenceStatus.LATE;
        }

        return AttendenceStatus.PRESENT;
    }

    private void validateTimings(
            LocalDate attendanceDate,
            LocalDateTime checkIn,
            LocalDateTime checkOut
    ) {

        if (attendanceDate == null
                || checkIn == null
                || checkOut == null) {

            throw new BadRequestException(
                    "Attendance date and both timings are required"
            );
        }

        if (!checkIn.toLocalDate().equals(attendanceDate)
                || !checkOut.toLocalDate().equals(attendanceDate)) {

            throw new BadRequestException(
                    "Attendance timings must belong to the same date"
            );
        }

        if (!checkOut.isAfter(checkIn)) {

            throw new BadRequestException(
                    "Check-out must be after check-in"
            );
        }
    }
}