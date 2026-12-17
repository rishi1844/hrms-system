package com.hrms_backend.Controller;

import com.hrms_backend.DTO.HolidayReq;
import com.hrms_backend.DTO.HolidayRes;
import com.hrms_backend.Service.HolidayService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/hr/holidays")
public class HRHolidayController {

    private final HolidayService holidayService;

    public HRHolidayController(HolidayService holidayService) {
        this.holidayService = holidayService;
    }

    @PostMapping
    public ResponseEntity<HolidayRes> createHoliday(
            @Valid @RequestBody HolidayReq request) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(holidayService.createHoliday(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<HolidayRes> updateHoliday(
            @PathVariable Long id,
            @Valid @RequestBody HolidayReq request) {

        return ResponseEntity.ok(
                holidayService.updateHoliday(id, request)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteHoliday(
            @PathVariable Long id) {

        holidayService.deleteHoliday(id);

        return ResponseEntity.noContent().build();
    }
}