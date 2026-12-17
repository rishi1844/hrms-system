package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeavePolicyReq;
import com.hrms_backend.DTO.LeavePolicyRes;
import com.hrms_backend.Service.LeavePolicyService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/hr/leave-policies")
public class HRLeavePolicyController {

    private final LeavePolicyService leavePolicyService;

    public HRLeavePolicyController(
            LeavePolicyService leavePolicyService
    ) {
        this.leavePolicyService = leavePolicyService;
    }

    // 1. Create leave policy

    @PostMapping
    public ResponseEntity<LeavePolicyRes> createLeavePolicy(
            @Valid @RequestBody LeavePolicyReq request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        leavePolicyService.createLeavePolicy(request)
                );
    }

    // 2. Get all leave policies

    @GetMapping
    public ResponseEntity<Page<LeavePolicyRes>> getAllLeavePolicies(

            @PageableDefault(
                    size = 10,
                    sort = "leaveYear",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                leavePolicyService.getAllLeavePolicies(pageable)
        );
    }

    // 3. Get leave policy by ID

    @GetMapping("/{id}")
    public ResponseEntity<LeavePolicyRes> getLeavePolicyById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                leavePolicyService.getLeavePolicyById(id)
        );
    }

    // 4. Get leave policies by year

    @GetMapping("/year")
    public ResponseEntity<List<LeavePolicyRes>>
    getLeavePolicyByLeaveYear(

            @RequestParam Integer leaveYear
    ) {

        return ResponseEntity.ok(
                leavePolicyService
                        .getLeavePolicyByLeaveYear(leaveYear)
        );
    }

    // 5. Update leave policy

    @PutMapping("/{id}")
    public ResponseEntity<LeavePolicyRes> updateLeavePolicy(

            @PathVariable Long id,

            @Valid @RequestBody LeavePolicyReq request
    ) {

        return ResponseEntity.ok(
                leavePolicyService.updateLeavePolicy(
                        id,
                        request
                )
        );
    }
}