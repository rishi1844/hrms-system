package com.hrms_backend.Controller;

import com.hrms_backend.DTO.AttendanceGenerationRes;
import com.hrms_backend.DTO.MonthlyAttendanceSummaryRes;

import com.hrms_backend.Service.AttendanceGenerationService;
import com.hrms_backend.Service.AttendanceSummaryService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/hr/attendance-management")
public class HRAttendanceManagementController {

    private final AttendanceGenerationService
            attendanceGenerationService;

    private final AttendanceSummaryService
            attendanceSummaryService;

    public HRAttendanceManagementController(
            AttendanceGenerationService attendanceGenerationService,
            AttendanceSummaryService attendanceSummaryService
    ) {

        this.attendanceGenerationService =
                attendanceGenerationService;

        this.attendanceSummaryService =
                attendanceSummaryService;
    }

    // 1. Manually generate or reconcile attendance

    @PostMapping("/generate")
    public ResponseEntity<AttendanceGenerationRes>
    generateAttendance(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {

        return ResponseEntity.ok(
                attendanceGenerationService
                        .generateForDate(date)
        );
    }

    // 2. Get employee monthly attendance summary

    @GetMapping("/summary/{employeeId}")
    public ResponseEntity<MonthlyAttendanceSummaryRes>
    getEmployeeSummary(

            @PathVariable Long employeeId,

            @RequestParam Integer year,

            @RequestParam Integer month
    ) {

        return ResponseEntity.ok(
                attendanceSummaryService
                        .getEmployeeSummary(
                                employeeId,
                                year,
                                month
                        )
        );
    }
}