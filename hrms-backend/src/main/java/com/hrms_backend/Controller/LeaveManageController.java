package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeaveManageRes;
import com.hrms_backend.Service.LeaveManageService;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/leave-balances")
public class LeaveManageController {

    private final LeaveManageService leaveManageService;

    public LeaveManageController(
            LeaveManageService leaveManageService
    ) {
        this.leaveManageService = leaveManageService;
    }

    @GetMapping("/my")
    public ResponseEntity<List<LeaveManageRes>>
    getMyLeaveBalances(

            @RequestParam Integer leaveYear,

            Authentication authentication
    ) {

        return ResponseEntity.ok(
                leaveManageService.getMyLeaveBalances(
                        authentication.getName(),
                        leaveYear
                )
        );
    }
}