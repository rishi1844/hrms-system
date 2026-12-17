package com.hrms_backend.Service;

import com.hrms_backend.DTO.HolidayReq;
import com.hrms_backend.DTO.HolidayRes;
import com.hrms_backend.Entity.Holiday;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.HolidayRepo;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
@Transactional(readOnly = true)
public class HolidayService {

    private final HolidayRepo holidayRepo;

    public HolidayService(HolidayRepo holidayRepo) {
        this.holidayRepo = holidayRepo;
    }

    @Transactional
    public HolidayRes createHoliday(HolidayReq request) {

        if (holidayRepo.existsByHolidayDate(request.getDate())) {
            throw new ResourceConflictException(
                    "Holiday already exists on this date"
            );
        }

        Holiday holiday = new Holiday();

        holiday.setName(request.getName().trim());
        holiday.setDescription(request.getDescription().trim());
        holiday.setHolidayDate(request.getDate());
        holiday.setType(request.getHolidayType());

        return convertToResponse(
                holidayRepo.saveAndFlush(holiday)
        );
    }

    public Page<HolidayRes> getAllHolidays(Pageable pageable) {

        return holidayRepo.findAll(pageable)
                .map(this::convertToResponse);
    }

    public HolidayRes getHolidayById(Long id) {

        Holiday holiday = holidayRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Holiday not found with id: " + id
                        ));

        return convertToResponse(holiday);
    }

    @Transactional
    public HolidayRes updateHoliday(Long id, HolidayReq req) {

        Holiday holiday = holidayRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Holiday not found with id: " + id
                        ));

        if (holidayRepo.existsByHolidayDateAndIdNot(
                req.getDate(), id)) {

            throw new ResourceConflictException(
                    "Holiday already exists on this date"
            );
        }

        holiday.setName(req.getName().trim());
        holiday.setDescription(req.getDescription().trim());
        holiday.setHolidayDate(req.getDate());
        holiday.setType(req.getHolidayType());

        return convertToResponse(
                holidayRepo.saveAndFlush(holiday)
        );
    }

    @Transactional
    public void deleteHoliday(Long id) {

        Holiday holiday = holidayRepo.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Holiday not found with id: " + id
                        ));

        holidayRepo.delete(holiday);
    }

    public Page<HolidayRes> getUpcomingHolidays(
            Pageable pageable) {

        LocalDate today = LocalDate.now(
                ZoneId.of("Asia/Kolkata")
        );

        return getUpcomingHolidays(today, pageable);
    }

    Page<HolidayRes> getUpcomingHolidays(LocalDate fromDate, Pageable pageable) {
        return holidayRepo
                .findByHolidayDateGreaterThanEqual(fromDate, pageable)
                .map(this::convertToResponse);
    }

    public Page<HolidayRes> getHolidayByType(
            HolidayType holidayType,
            Pageable pageable) {

        return holidayRepo
                .findByType(holidayType, pageable)
                .map(this::convertToResponse);
    }

    public Page<HolidayRes> searchHoliday(
            String name,
            Pageable pageable) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Holiday name cannot be empty"
            );
        }

        return holidayRepo
                .findByNameContainingIgnoreCase(
                        name.trim(), pageable
                )
                .map(this::convertToResponse);
    }

    public Page<HolidayRes> getHolidayByDate(
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable) {

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException(
                    "Start date and end date are required"
            );
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException(
                    "Start date cannot be after end date"
            );
        }

        return holidayRepo
                .findByHolidayDateBetween(
                        startDate, endDate, pageable
                )
                .map(this::convertToResponse);
    }

    private HolidayRes convertToResponse(Holiday holiday) {

        HolidayRes response = new HolidayRes();

        response.setId(holiday.getId());
        response.setName(holiday.getName());
        response.setDescription(holiday.getDescription());
        response.setHolidayDate(holiday.getHolidayDate());
        response.setHolidayType(holiday.getType());

        response.setCreatedAt(holiday.getCreatedDate());
        response.setUpdatedAt(holiday.getUpdatedDate());

        return response;
    }
}
