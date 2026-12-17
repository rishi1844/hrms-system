package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeShiftReq;
import com.hrms_backend.DTO.EmployeeShiftRes;
import com.hrms_backend.DTO.EmployeeShiftEndReq;
import com.hrms_backend.Service.EmployeeShiftService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/hr/employee-shifts")
public class HREmployeeShiftController {

    private final EmployeeShiftService employeeShiftService;

    public HREmployeeShiftController(
            EmployeeShiftService employeeShiftService
    ) {

        this.employeeShiftService = employeeShiftService;
    }

    @PostMapping
    public ResponseEntity<EmployeeShiftRes> assignShift(
            @Valid @RequestBody EmployeeShiftReq request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        employeeShiftService.assignShift(
                                request,
                                userDetails.getUsername()
                        )
                );
    }

    @GetMapping
    public ResponseEntity<Page<EmployeeShiftRes>>
    getAllAssignments(
            @PageableDefault(
                    size = 10,
                    sort = "effectiveFrom",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getAllAssignments(pageable)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmployeeShiftRes> getAssignmentById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getAssignmentById(id)
        );
    }

    @GetMapping("/employee/{employeeId}")
    public ResponseEntity<Page<EmployeeShiftRes>>
    getEmployeeAssignments(
            @PathVariable Long employeeId,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getEmployeeAssignments(
                        employeeId,
                        pageable
                )
        );
    }

    @GetMapping("/shift/{shiftId}")
    public ResponseEntity<Page<EmployeeShiftRes>>
    getAssignmentsByShift(
            @PathVariable Long shiftId,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getAssignmentsByShift(
                        shiftId,
                        pageable
                )
        );
    }

    @GetMapping("/employee/{employeeId}/date")
    public ResponseEntity<EmployeeShiftRes>
    getEmployeeShiftByDate(
            @PathVariable Long employeeId,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getEmployeeShiftByDate(
                        employeeId,
                        date
                )
        );
    }

    @PatchMapping("/{id}/end")
    public ResponseEntity<EmployeeShiftRes> endAssignment(
            @PathVariable Long id,

            @Valid @RequestBody EmployeeShiftEndReq request,

            @AuthenticationPrincipal UserDetails userDetails
    ) {

        return ResponseEntity.ok(
                employeeShiftService.endAssignment(
                        id,
                        request.getEffectiveTo(),
                        userDetails.getUsername()
                )
        );
    }
}