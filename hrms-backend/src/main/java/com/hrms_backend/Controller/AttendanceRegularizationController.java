package com.hrms_backend.Controller;

import com.hrms_backend.DTO.AttendanceRegularizationReq;
import com.hrms_backend.DTO.AttendanceRegularizationRes;
import com.hrms_backend.Service.AttendanceRegularizationService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/attendance/regularizations")
public class AttendanceRegularizationController {

    private final AttendanceRegularizationService regularizationService;

    public AttendanceRegularizationController(AttendanceRegularizationService regularizationService) {
        this.regularizationService = regularizationService;
    }

    // 1. Apply for regularization

    @PostMapping
    public ResponseEntity<AttendanceRegularizationRes> applyRegularization(@AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody AttendanceRegularizationReq request) {

        return ResponseEntity.status(HttpStatus.CREATED).body(regularizationService.applyRegularization(userDetails.getUsername(), request));
    }

    // 2. Get own requests

    @GetMapping("/my")
    public ResponseEntity<Page<AttendanceRegularizationRes>> getMyRequests(
            @AuthenticationPrincipal UserDetails userDetails,
            @PageableDefault(size = 10, sort = "createdDate", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(regularizationService.getMyRequests(userDetails.getUsername(), pageable));
    }

    // 3. Get own request by ID

    @GetMapping("/{id}")
    public ResponseEntity<AttendanceRegularizationRes> getMyRequestById(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {

        return ResponseEntity.ok(regularizationService.getMyRequestById(userDetails.getUsername(), id));
    }

    // 4. Cancel pending request

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AttendanceRegularizationRes> cancelRequest(@PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails) {

        return ResponseEntity.ok(regularizationService.cancelRequest(userDetails.getUsername(), id));
    }
}