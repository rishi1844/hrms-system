package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeaveAdjustmentHistoryRes;
import com.hrms_backend.Service.LeaveAdjustmentHistoryService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/leave-adjustments")
public class HRLeaveAdjustmentHistoryController {

    private final LeaveAdjustmentHistoryService historyService;

    public HRLeaveAdjustmentHistoryController(
            LeaveAdjustmentHistoryService historyService
    ) {
        this.historyService = historyService;
    }

    // 1. Get all histories

    @GetMapping
    public ResponseEntity<Page<LeaveAdjustmentHistoryRes>>
    getAllHistories(

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                historyService.getAllHistories(pageable)
        );
    }

    // 2. Get history by ID

    @GetMapping("/{id}")
    public ResponseEntity<LeaveAdjustmentHistoryRes>
    getHistoryById(@PathVariable Long id) {

        return ResponseEntity.ok(
                historyService.getHistoryById(id)
        );
    }

    // 3. Get employee history

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<Page<LeaveAdjustmentHistoryRes>>
    getEmployeeHistory(

            @PathVariable Long employeeId,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                historyService.getEmployeeHistory(
                        employeeId,
                        pageable
                )
        );
    }

    // 4. Get leave balance history

    @GetMapping("/balance/{leaveBalanceId}")
    public ResponseEntity<Page<LeaveAdjustmentHistoryRes>>
    getBalanceHistory(

            @PathVariable Long leaveBalanceId,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                historyService.getBalanceHistory(
                        leaveBalanceId,
                        pageable
                )
        );
    }

    // 5. Get history by year

    @GetMapping("/year")
    public ResponseEntity<Page<LeaveAdjustmentHistoryRes>>
    getHistoryByYear(

            @RequestParam Integer leaveYear,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                historyService.getHistoryByYear(
                        leaveYear,
                        pageable
                )
        );
    }

    // 6. Get history by HR/Admin user

    @GetMapping("/user/{userId}")
    public ResponseEntity<Page<LeaveAdjustmentHistoryRes>>
    getHistoryByUser(

            @PathVariable Long userId,

            @PageableDefault(
                    size = 10,
                    sort = "createdDate",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                historyService.getHistoryByUser(
                        userId,
                        pageable
                )
        );
    }
}