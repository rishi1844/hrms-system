package com.hrms_backend.Service;

import com.hrms_backend.Entity.Holiday;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Entity.WorkPolicy;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import com.hrms_backend.Repository.HolidayRepo;
import com.hrms_backend.Repository.WorkPolicyRepo;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LeaveDayCalculationService {

    private final WorkPolicyRepo workPolicyRepo;
    private final HolidayRepo holidayRepo;

    public LeaveDayCalculationService(WorkPolicyRepo workPolicyRepo, HolidayRepo holidayRepo) {
        this.workPolicyRepo = workPolicyRepo;
        this.holidayRepo = holidayRepo;
    }

    // 1. Calculate actual leave days

    public int calculateLeaveDays(LocalDate startDate, LocalDate endDate) {

        validateDateRange(startDate, endDate);

        Integer leaveYear = startDate.getYear();

        WorkPolicy workPolicy = workPolicyRepo.findByLeaveYear(leaveYear).orElseThrow(() ->
                new ResourceNotFoundException("Work policy not found for year: " + leaveYear));

        Set<LocalDate> holidayDates = workPolicy.getExcludeHolidays() ? getHolidayDates(startDate, endDate) : Set.of();

        int leaveDays = 0;

        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {

            // Skip weekly off

            if (workPolicy.getExcludeWeeklyOffs() && isWeeklyOff(date, workPolicy)) {
                continue;
            }

            // Skip holiday

            if (workPolicy.getExcludeHolidays() && isHoliday(date, holidayDates)) {
                continue;
            }

            leaveDays++;
        }

        return leaveDays;
    }

    // 2. Validate date range

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {

        if (startDate == null || endDate == null) {
            throw new BadRequestException("Start date and end date are required");
        }

        if (startDate.isAfter(endDate)) {
            throw new BadRequestException("Start date cannot be after end date");
        }

        if (startDate.getYear() < 2000 || endDate.getYear() > 9999) {
            throw new BadRequestException("Invalid leave year");
        }

        if (startDate.getYear() != endDate.getYear()) {
            throw new BadRequestException("Leave dates must belong to the same year");
        }
    }

    // 3. Fetch holiday dates

    private Set<LocalDate> getHolidayDates(LocalDate startDate, LocalDate endDate) {

        List<Holiday> holidays = holidayRepo.findByHolidayDateBetween(startDate, endDate);

        return holidays.stream().filter(holiday -> holiday.getType() != HolidayType.OPTIONAL).map(Holiday::getHolidayDate).collect(Collectors.toSet());
    }

    // 4. Check whether date is a weekly off

    private boolean isWeeklyOff(LocalDate date, WorkPolicy workPolicy) {

        return workPolicy.getWeeklyOffDays().contains(date.getDayOfWeek());
    }

    // 5. Check whether date is a holiday

    private boolean isHoliday(LocalDate date, Set<LocalDate> holidayDates) {

        return holidayDates.contains(date);
    }
}