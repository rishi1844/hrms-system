package com.hrms_backend.Controller;

import com.hrms_backend.DTO.HolidayRes;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Service.HolidayService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/holidays")
public class HolidayController {

    private final HolidayService holidayService;

    public HolidayController(HolidayService holidayService) {
        this.holidayService = holidayService;
    }

    @GetMapping
    public ResponseEntity<Page<HolidayRes>> getAllHolidays(
            @PageableDefault(
                    size = 10,
                    sort = "holidayDate",
                    direction = Sort.Direction.ASC
            ) Pageable pageable) {

        return ResponseEntity.ok(
                holidayService.getAllHolidays(pageable)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<HolidayRes> getHolidayById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                holidayService.getHolidayById(id)
        );
    }

    @GetMapping("/upcoming")
    public ResponseEntity<Page<HolidayRes>> getUpcomingHolidays(
            @PageableDefault(
                    size = 10,
                    sort = "holidayDate",
                    direction = Sort.Direction.ASC
            ) Pageable pageable) {

        return ResponseEntity.ok(
                holidayService.getUpcomingHolidays(pageable)
        );
    }

    @GetMapping("/type")
    public ResponseEntity<Page<HolidayRes>> getHolidayByType(
            @RequestParam HolidayType holidayType,
            @PageableDefault(
                    size = 10,
                    sort = "holidayDate",
                    direction = Sort.Direction.ASC
            ) Pageable pageable) {

        return ResponseEntity.ok(
                holidayService.getHolidayByType(
                        holidayType, pageable
                )
        );
    }

    @GetMapping("/search")
    public ResponseEntity<Page<HolidayRes>> searchHoliday(
            @RequestParam String name,
            @PageableDefault(
                    size = 10,
                    sort = "holidayDate",
                    direction = Sort.Direction.ASC
            ) Pageable pageable) {

        return ResponseEntity.ok(
                holidayService.searchHoliday(name, pageable)
        );
    }

    @GetMapping("/date-range")
    public ResponseEntity<Page<HolidayRes>> getHolidayByDate(
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            @PageableDefault(
                    size = 10,
                    sort = "holidayDate",
                    direction = Sort.Direction.ASC
            ) Pageable pageable) {

        return ResponseEntity.ok(
                holidayService.getHolidayByDate(
                        startDate, endDate, pageable
                )
        );
    }
}