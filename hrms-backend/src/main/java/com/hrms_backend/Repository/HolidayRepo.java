package com.hrms_backend.Repository;

import com.hrms_backend.Entity.Holiday;
import com.hrms_backend.Entity.HolidayType;
import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HolidayRepo extends JpaRepository<Holiday, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Holiday h where h.holidayDate between :from and :to order by h.id")
    List<Holiday> lockHolidaysForReminders(LocalDate from, LocalDate to);

    boolean existsByHolidayDate(LocalDate holidayDate);

    boolean existsByHolidayDateAndIdNot(
            LocalDate holidayDate,
            Long id
    );

    Page<Holiday> findByHolidayDateBetween(
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );

    Page<Holiday> findByHolidayDateGreaterThanEqual(
            LocalDate startDate,
            Pageable pageable
    );

    Page<Holiday> findByType(
            HolidayType holidayType,
            Pageable pageable
    );

    Page<Holiday> findByNameContainingIgnoreCase(
            String name,
            Pageable pageable
    );


    List<Holiday> findByHolidayDateBetween(
            LocalDate startDate,
            LocalDate endDate
    );

    Optional<Holiday> findByHolidayDate(
            LocalDate holidayDate
    );
}
