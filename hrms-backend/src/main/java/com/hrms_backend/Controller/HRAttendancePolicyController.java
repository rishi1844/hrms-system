package com.hrms_backend.Controller;

import com.hrms_backend.DTO.AttendancePolicyReq;
import com.hrms_backend.DTO.AttendancePolicyRes;
import com.hrms_backend.Service.AttendancePolicyService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/attendance-policies")
public class HRAttendancePolicyController {

    private final AttendancePolicyService policyService;

    public HRAttendancePolicyController(
            AttendancePolicyService policyService
    ) {
        this.policyService = policyService;
    }

    @PostMapping
    public ResponseEntity<AttendancePolicyRes> createPolicy(
            @Valid @RequestBody AttendancePolicyReq request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(policyService.createPolicy(request));
    }

    @GetMapping
    public ResponseEntity<Page<AttendancePolicyRes>>
    getAllPolicies(
            @PageableDefault(size = 10, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                policyService.getAllPolicies(pageable)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<AttendancePolicyRes> getPolicyById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                policyService.getPolicyById(id)
        );
    }

    @GetMapping("/status")
    public ResponseEntity<Page<AttendancePolicyRes>>
    getPoliciesByStatus(
            @RequestParam Boolean active,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                policyService.getPoliciesByStatus(
                        active,
                        pageable
                )
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<AttendancePolicyRes> updatePolicy(
            @PathVariable Long id,
            @Valid @RequestBody AttendancePolicyReq request
    ) {

        return ResponseEntity.ok(
                policyService.updatePolicy(id, request)
        );
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AttendancePolicyRes> changeStatus(
            @PathVariable Long id,
            @RequestParam Boolean active
    ) {

        return ResponseEntity.ok(
                policyService.changeStatus(id, active)
        );
    }
}