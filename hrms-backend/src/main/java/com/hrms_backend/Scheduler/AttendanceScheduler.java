package com.hrms_backend.Scheduler;

import com.hrms_backend.DTO.AttendanceGenerationRes;

import com.hrms_backend.Service.AttendanceGenerationService;

import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
@Slf4j
public class AttendanceScheduler {

    private final AttendanceGenerationService
            attendanceGenerationService;

    private static final ZoneId ZONE_ID =
            ZoneId.of("Asia/Kolkata");

    public AttendanceScheduler(
            AttendanceGenerationService attendanceGenerationService
    ) {

        this.attendanceGenerationService =
                attendanceGenerationService;
    }

    @Scheduled(
            cron = "${hrms.attendance.generation-cron:0 0 1 * * *}",
            zone = "Asia/Kolkata"
    )
    public void generateDailyAttendance() {

        LocalDate yesterday =
                LocalDate.now(ZONE_ID).minusDays(1);

        log.info(
                "Starting attendance generation for {}",
                yesterday
        );

        try {

            AttendanceGenerationRes result =
                    attendanceGenerationService
                            .generateForDate(yesterday);

            log.info(
                    """
                    Attendance generation completed.
                    Date: {}
                    Employees: {}
                    Generated: {}
                    Updated: {}
                    Skipped: {}
                    Failed: {}
                    """,
                    result.getAttendanceDate(),
                    result.getTotalEmployees(),
                    result.getGeneratedRecords(),
                    result.getUpdatedRecords(),
                    result.getSkippedRecords(),
                    result.getFailedRecords()
            );

        } catch (Exception ex) {

            log.error(
                    "Daily attendance generation failed for {}",
                    yesterday,
                    ex
            );
        }
    }
}