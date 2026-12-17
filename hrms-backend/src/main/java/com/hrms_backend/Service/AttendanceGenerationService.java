package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceGenerationRes;

import com.hrms_backend.Entity.AttendanceGenerationResult;

import com.hrms_backend.Repository.EmployeeShiftRepo;

import com.hrms_backend.Exception.BadRequestException;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
@Slf4j
public class AttendanceGenerationService {

    private final EmployeeShiftRepo employeeShiftRepo;

    private final DailyAttendanceService dailyAttendanceService;

    private static final ZoneId ZONE_ID =
            ZoneId.of("Asia/Kolkata");

    public AttendanceGenerationService(
            EmployeeShiftRepo employeeShiftRepo,
            DailyAttendanceService dailyAttendanceService
    ) {

        this.employeeShiftRepo = employeeShiftRepo;

        this.dailyAttendanceService =
                dailyAttendanceService;
    }

    public AttendanceGenerationRes generateForDate(
            LocalDate date
    ) {

        validateDate(date);

        List<Long> employeeIds =
                employeeShiftRepo.findAssignedEmployeeIds(date);

        AttendanceGenerationRes response =
                new AttendanceGenerationRes();

        response.setAttendanceDate(date);

        response.setTotalEmployees(
                (long) employeeIds.size()
        );

        for (Long employeeId : employeeIds) {

            try {

                AttendanceGenerationResult result =
                        dailyAttendanceService.generateAttendance(
                                employeeId,
                                date
                        );

                switch (result) {

                    case GENERATED ->
                            response.setGeneratedRecords(
                                    response.getGeneratedRecords() + 1
                            );

                    case UPDATED ->
                            response.setUpdatedRecords(
                                    response.getUpdatedRecords() + 1
                            );

                    case SKIPPED ->
                            response.setSkippedRecords(
                                    response.getSkippedRecords() + 1
                            );
                }

            } catch (Exception ex) {

                response.setFailedRecords(
                        response.getFailedRecords() + 1
                );

                response.getFailures().put(
                        employeeId,
                        "Attendance generation failed"
                );

                log.error(
                        "Attendance generation failed for employee {} on {}",
                        employeeId,
                        date,
                        ex
                );
            }
        }

        return response;
    }

    private void validateDate(LocalDate date) {

        if (date == null
                || !date.isBefore(LocalDate.now(ZONE_ID))) {

            throw new BadRequestException(
                    "Attendance generation requires a past date"
            );
        }
    }
}