package com.hrms_backend.Controller;

import com.hrms_backend.DTO.AttendanceRegularizationRes;
import com.hrms_backend.DTO.RegularizationRejectReq;
import com.hrms_backend.Entity.RegularizationStatus;
import com.hrms_backend.Service.AttendanceRegularizationService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/hr/attendance/regularizations")
public class HRAttendanceRegularizationController {

    private final AttendanceRegularizationService
            regularizationService;

    public HRAttendanceRegularizationController(
            AttendanceRegularizationService regularizationService
    ) {
        this.regularizationService = regularizationService;
    }

    // 1. Get all requests

    @GetMapping
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getAllRequests(

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService.getAllRequests(pageable)
        );
    }

    // 2. Get request by ID

    @GetMapping("/{id}")
    public ResponseEntity<AttendanceRegularizationRes>
    getRequestById(@PathVariable Long id) {

        return ResponseEntity.ok(
                regularizationService.getRequestById(id)
        );
    }

    // 3. Get pending requests

    @GetMapping("/pending")
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getPendingRequests(

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService.getPendingRequests(pageable)
        );
    }

    // 4. Get employee-specific requests

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getEmployeeRequests(

            @PathVariable Long employeeId,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService.getEmployeeRequests(
                        employeeId,
                        pageable
                )
        );
    }

    // 5. Filter requests by status

    @GetMapping("/status")
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getRequestsByStatus(

            @RequestParam RegularizationStatus status,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService.getRequestsByStatus(
                        status,
                        pageable
                )
        );
    }

    // 6. Filter requests by date range

    @GetMapping("/date-range")
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getRequestsByDateRange(

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService.getRequestsByDateRange(
                        startDate,
                        endDate,
                        pageable
                )
        );
    }

    // 7. Filter by status and date range

    @GetMapping("/filter")
    public ResponseEntity<Page<AttendanceRegularizationRes>>
    getRequestsByStatusAndDateRange(

            @RequestParam RegularizationStatus status,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                regularizationService
                        .getRequestsByStatusAndDateRange(
                                status,
                                startDate,
                                endDate,
                                pageable
                        )
        );
    }

    // 8. Approve request

    @PatchMapping("/{id}/approve")
    public ResponseEntity<AttendanceRegularizationRes>
    approveRequest(

            @PathVariable Long id,

            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return ResponseEntity.ok(
                regularizationService.approveRequest(
                        id,
                        userDetails.getUsername()
                )
        );
    }

    // 9. Reject request

    @PatchMapping("/{id}/reject")
    public ResponseEntity<AttendanceRegularizationRes>
    rejectRequest(

            @PathVariable Long id,

            @Valid @RequestBody
            RegularizationRejectReq request,

            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return ResponseEntity.ok(
                regularizationService.rejectRequest(
                        id,
                        request.getRejectionReason(),
                        userDetails.getUsername()
                )
        );
    }
}