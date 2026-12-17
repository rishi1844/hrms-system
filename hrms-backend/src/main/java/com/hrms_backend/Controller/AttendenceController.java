package com.hrms_backend.Controller;

import com.hrms_backend.DTO.CheckInReq;
import com.hrms_backend.DTO.CheckInRes;
import com.hrms_backend.Service.AttendenceService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/attendance")
public class AttendenceController {

    private final AttendenceService attendenceService;

    public AttendenceController(AttendenceService attendenceService) {
        this.attendenceService = attendenceService;
    }

    // Employee check-in
    @PostMapping("/check-in")
    public ResponseEntity<CheckInRes> checkIn(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody CheckInReq request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attendenceService.checkIn(
                        userDetails.getUsername(), request));
    }

    // Employee check-out
    @PatchMapping("/check-out")
    public ResponseEntity<CheckInRes> checkOut(
            @AuthenticationPrincipal UserDetails userDetails) {

        return ResponseEntity.ok(
                attendenceService.checkOut(userDetails.getUsername()));
    }

    // Employee can see only their own attendance
    @GetMapping("/my")
    public ResponseEntity<Page<CheckInRes>> getMyAttendance(
            @AuthenticationPrincipal UserDetails userDetails,
            Pageable pageable) {

        return ResponseEntity.ok(
                attendenceService.getMyAttendance(
                        userDetails.getUsername(), pageable));
    }

    // HR/Admin: all employee attendance
    @GetMapping("/admin/all")
    public ResponseEntity<Page<CheckInRes>> getAllAttendance(
            Pageable pageable) {

        return ResponseEntity.ok(
                attendenceService.getAllAttendance(pageable));
    }

    // HR/Admin: attendance by date
    @GetMapping("/admin/date")
    public ResponseEntity<Page<CheckInRes>> getAttendanceByDate(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date,
            Pageable pageable) {

        return ResponseEntity.ok(
                attendenceService.getAttendanceByDate(date, pageable));
    }
}