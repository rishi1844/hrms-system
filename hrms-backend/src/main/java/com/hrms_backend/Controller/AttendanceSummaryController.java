package com.hrms_backend.Controller;

import com.hrms_backend.DTO.MonthlyAttendanceSummaryRes;

import com.hrms_backend.Service.AttendanceSummaryService;

import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/attendance/summary")
public class AttendanceSummaryController {

    private final AttendanceSummaryService
            attendanceSummaryService;

    public AttendanceSummaryController(
            AttendanceSummaryService attendanceSummaryService
    ) {

        this.attendanceSummaryService =
                attendanceSummaryService;
    }

    @GetMapping("/my")
    public ResponseEntity<MonthlyAttendanceSummaryRes>
    getMySummary(

            @AuthenticationPrincipal
            UserDetails userDetails,

            @RequestParam Integer year,

            @RequestParam Integer month
    ) {

        return ResponseEntity.ok(
                attendanceSummaryService.getMySummary(
                        userDetails.getUsername(),
                        year,
                        month
                )
        );
    }
}