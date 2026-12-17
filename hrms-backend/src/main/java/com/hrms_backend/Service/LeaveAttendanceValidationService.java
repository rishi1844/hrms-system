package com.hrms_backend.Service;

import com.hrms_backend.Entity.Attendance;
import com.hrms_backend.Entity.Leave;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Entity.WorkPolicy;

import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.HolidayRepo;
import com.hrms_backend.Repository.WorkPolicyRepo;

import com.hrms_backend.Exception.ResourceConflictException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LeaveAttendanceValidationService {

    private final AttendenceRepo attendenceRepo;

    private final WorkPolicyRepo workPolicyRepo;

    private final HolidayRepo holidayRepo;

    public LeaveAttendanceValidationService(
            AttendenceRepo attendenceRepo,
            WorkPolicyRepo workPolicyRepo,
            HolidayRepo holidayRepo
    ) {

        this.attendenceRepo = attendenceRepo;
        this.workPolicyRepo = workPolicyRepo;
        this.holidayRepo = holidayRepo;
    }

    public void validateNoAttendanceConflict(
            Leave leave
    ) {
        List<Attendance> attendanceRecords = attendenceRepo
                .findByEmployee_IdAndAttendanceDateBetween(leave.getEmployee().getId(),
                        leave.getStartDate(), leave.getEndDate())
                .stream()
                .filter(attendance -> attendance.getCheckIn() != null || attendance.getCheckOut() != null)
                .toList();
        if (attendanceRecords.isEmpty()) {
            return;
        }

        WorkPolicy policy = workPolicyRepo
                .findByLeaveYear(
                        leave.getStartDate().getYear()
                )
                .orElseThrow(() ->
                        new ResourceConflictException(
                                "Work policy not configured"
                        ));

        Set<LocalDate> holidayDates = holidayRepo
                .findByHolidayDateBetween(
                        leave.getStartDate(),
                        leave.getEndDate()
                )
                .stream()
                .filter(h ->
                        h.getType() != HolidayType.OPTIONAL
                )
                .map(h -> h.getHolidayDate())
                .collect(Collectors.toSet());

        for (Attendance attendance : attendanceRecords) {

            LocalDate date =
                    attendance.getAttendanceDate();

            boolean excludedHoliday =
                    Boolean.TRUE.equals(
                            policy.getExcludeHolidays()
                    )
                            && holidayDates.contains(date);

            boolean excludedWeeklyOff =
                    Boolean.TRUE.equals(
                            policy.getExcludeWeeklyOffs()
                    )
                            && policy.getWeeklyOffDays()
                            .contains(date.getDayOfWeek());

            if (!excludedHoliday && !excludedWeeklyOff) {
                throw new ResourceConflictException(
                        "Actual attendance exists for leave date: "
                                + date
                );
            }
        }
    }
}
