
package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeaveRes;
import com.hrms_backend.DTO.LeaveRejectReq;
import com.hrms_backend.Service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDate;

@RestController
@RequestMapping("/hr/leaves")
public class HRLeaveController {

    private final LeaveService leaveService;

    public HRLeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    // 1. Get all pending leaves
    @GetMapping("/pending")
    public ResponseEntity<Page<LeaveRes>> getPendingLeaves(
            Pageable pageable) {

        return ResponseEntity.ok(
                leaveService.getPendingLeaves(pageable)
        );
    }

    // 2. Approve leave
    @PatchMapping("/{leaveId}/approve")
    public ResponseEntity<LeaveRes> approveLeave(
            @PathVariable Long leaveId, Principal principal) {

        return ResponseEntity.ok(
                leaveService.approveLeave(leaveId, principal.getName())
        );
    }

    // 3. Reject leave
    @PatchMapping("/{leaveId}/reject")
    public ResponseEntity<LeaveRes> rejectLeave(
            @PathVariable Long leaveId,
            @Valid @RequestBody LeaveRejectReq request, Principal principal) {

        return ResponseEntity.ok(
                leaveService.rejectLeave(
                        leaveId,
                        request.getRejectionReason(),
                        principal.getName()
                )
        );
    }

    // 4. Get leaves by date range
    @GetMapping("/date-range")
    public ResponseEntity<Page<LeaveRes>> getDateRange(
            @RequestParam LocalDate fromDate,
            @RequestParam LocalDate toDate,
            Pageable pageable) {

        return ResponseEntity.ok(
                leaveService.getLeavesByDateRange(
                        fromDate,
                        toDate,
                        pageable
                )
        );
    }
}
