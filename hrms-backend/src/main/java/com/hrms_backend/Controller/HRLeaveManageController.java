package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeaveManageRes;
import com.hrms_backend.DTO.LeaveBalanceAdjustReq;
import com.hrms_backend.Entity.LeaveType;
import com.hrms_backend.Service.LeaveManageService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/hr/leave-balances")
public class HRLeaveManageController {

    private final LeaveManageService leaveManageService;

    public HRLeaveManageController(
            LeaveManageService leaveManageService
    ) {
        this.leaveManageService = leaveManageService;
    }

    // 1. Initialize employee leave balances

    @PostMapping("/initialize")
    public ResponseEntity<List<LeaveManageRes>>
    initializeLeaveBalance(

            @RequestParam Long employeeId,
            @RequestParam Integer leaveYear
    ) {

        return ResponseEntity.ok(
                leaveManageService.initializeLeaveBalance(
                        employeeId,
                        leaveYear
                )
        );
    }

    // 2. Get all employee balances

    @GetMapping
    public ResponseEntity<Page<LeaveManageRes>>
    getAllLeaveBalances(

            @RequestParam Integer leaveYear,

            @PageableDefault(size = 10, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                leaveManageService.getAllLeaveBalances(
                        leaveYear,
                        pageable
                )
        );
    }

    // 3. Get balance by ID

    @GetMapping("/{id}")
    public ResponseEntity<LeaveManageRes>
    getLeaveBalanceById(@PathVariable Long id) {

        return ResponseEntity.ok(
                leaveManageService.getLeaveBalanceById(id)
        );
    }

    // 4. Get employee balances

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<List<LeaveManageRes>>
    getEmployeeLeaveBalances(

            @PathVariable Long employeeId,
            @RequestParam Integer leaveYear
    ) {

        return ResponseEntity.ok(
                leaveManageService.getEmployeeLeaveBalances(
                        employeeId,
                        leaveYear
                )
        );
    }

    // 5. Filter by leave type

    @GetMapping("/type")
    public ResponseEntity<Page<LeaveManageRes>>
    getLeaveBalancesByType(

            @RequestParam LeaveType leaveType,
            @RequestParam Integer leaveYear,

            @PageableDefault(size = 10, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                leaveManageService.getLeaveBalancesByType(
                        leaveType,
                        leaveYear,
                        pageable
                )
        );
    }

    // 6. Adjust employee leave balance

    @PatchMapping("/{id}/adjust")
    public ResponseEntity<LeaveManageRes>
    adjustLeaveBalance(

            @PathVariable Long id,

            @Valid @RequestBody LeaveBalanceAdjustReq req,

            Authentication authentication
    ) {

        return ResponseEntity.ok(
                leaveManageService.adjustLeaveBalance(
                        id,
                        req,
                        authentication.getName()
                )
        );
    }
}