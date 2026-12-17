package com.hrms_backend.Controller;

import com.hrms_backend.DTO.ShiftReq;
import com.hrms_backend.DTO.ShiftRes;
import com.hrms_backend.Service.ShiftService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/shifts")
public class HRShiftController {

    private final ShiftService shiftService;

    public HRShiftController(ShiftService shiftService) {

        this.shiftService = shiftService;
    }

    @PostMapping
    public ResponseEntity<ShiftRes> createShift(
            @Valid @RequestBody ShiftReq request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(shiftService.createShift(request));
    }

    @GetMapping
    public ResponseEntity<Page<ShiftRes>> getAllShifts(
            @PageableDefault(size = 10, sort = "id")
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                shiftService.getAllShifts(pageable)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ShiftRes> getShiftById(
            @PathVariable Long id
    ) {

        return ResponseEntity.ok(
                shiftService.getShiftById(id)
        );
    }

    @GetMapping("/status")
    public ResponseEntity<Page<ShiftRes>> getShiftsByStatus(
            @RequestParam Boolean active,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                shiftService.getShiftsByStatus(
                        active,
                        pageable
                )
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ShiftRes> updateShift(
            @PathVariable Long id,
            @Valid @RequestBody ShiftReq request
    ) {

        return ResponseEntity.ok(
                shiftService.updateShift(id, request)
        );
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ShiftRes> changeStatus(
            @PathVariable Long id,
            @RequestParam Boolean active
    ) {

        return ResponseEntity.ok(
                shiftService.changeStatus(id, active)
        );
    }
}