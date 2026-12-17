package com.hrms_backend.Controller;

import com.hrms_backend.DTO.WorkPolicyReq;
import com.hrms_backend.DTO.WorkPolicyRes;
import com.hrms_backend.Service.WorkPolicyService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/work-policies")
public class HRWorkPolicyController {

    private final WorkPolicyService workPolicyService;

    public HRWorkPolicyController(
            WorkPolicyService workPolicyService
    ) {
        this.workPolicyService = workPolicyService;
    }

    // 1. Create work policy

    @PostMapping
    public ResponseEntity<WorkPolicyRes> createWorkPolicy(

            @Valid @RequestBody WorkPolicyReq request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        workPolicyService.createWorkPolicy(request)
                );
    }

    // 2. Get all work policies

    @GetMapping
    public ResponseEntity<Page<WorkPolicyRes>> getAllWorkPolicies(

            @PageableDefault(
                    size = 10,
                    sort = "leaveYear",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                workPolicyService.getAllWorkPolicies(pageable)
        );
    }

    // 3. Get work policy by ID

    @GetMapping("/{id}")
    public ResponseEntity<WorkPolicyRes> getWorkPolicyById(

            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                workPolicyService.getWorkPolicyById(id)
        );
    }

    // 4. Get work policy by year

    @GetMapping("/year")
    public ResponseEntity<WorkPolicyRes> getWorkPolicyByLeaveYear(

            @RequestParam Integer leaveYear
    ) {

        return ResponseEntity.ok(
                workPolicyService
                        .getWorkPolicyByLeaveYear(leaveYear)
        );
    }

    // 5. Update work policy

    @PutMapping("/{id}")
    public ResponseEntity<WorkPolicyRes> updateWorkPolicy(

            @PathVariable Long id,

            @Valid @RequestBody WorkPolicyReq request
    ) {

        return ResponseEntity.ok(
                workPolicyService.updateWorkPolicy(
                        id,
                        request
                )
        );
    }
}