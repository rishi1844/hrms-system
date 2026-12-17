package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeShiftRes;
import com.hrms_backend.Service.EmployeeShiftService;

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
import java.time.ZoneId;

@RestController
@RequestMapping("/employee-shifts")
public class EmployeeShiftController {

    private final EmployeeShiftService employeeShiftService;

    public EmployeeShiftController(
            EmployeeShiftService employeeShiftService
    ) {

        this.employeeShiftService = employeeShiftService;
    }

    @GetMapping("/my")
    public ResponseEntity<EmployeeShiftRes> getMyShift(
            @AuthenticationPrincipal UserDetails userDetails,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate date
    ) {

        LocalDate requestedDate =
                date == null
                        ? LocalDate.now(
                        ZoneId.of("Asia/Kolkata")
                )
                        : date;

        return ResponseEntity.ok(
                employeeShiftService.getMyShift(
                        userDetails.getUsername(),
                        requestedDate
                )
        );
    }

    @GetMapping("/my/history")
    public ResponseEntity<Page<EmployeeShiftRes>>
    getMyShiftHistory(

            @AuthenticationPrincipal UserDetails userDetails,

            @PageableDefault(
                    size = 10,
                    sort = "effectiveFrom",
                    direction = Sort.Direction.DESC
            ) Pageable pageable
    ) {

        return ResponseEntity.ok(
                employeeShiftService.getMyShiftHistory(
                        userDetails.getUsername(),
                        pageable
                )
        );
    }
}