package com.hrms_backend.Repository;

import com.hrms_backend.Entity.AttendanceRegularization;
import com.hrms_backend.Entity.RegularizationStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Optional;

public interface AttendanceRegularizationRepo extends JpaRepository<AttendanceRegularization, Long> {

    long countByRegularizationStatus(RegularizationStatus regularizationStatus);

    Page<AttendanceRegularization> findByEmployee_Id(Long employeeId, Pageable pageable);

    Page<AttendanceRegularization> findByRegularizationStatus(RegularizationStatus regularizationStatus, Pageable pageable);

    Page<AttendanceRegularization> findByEmployee_IdAndRegularizationStatus(Long employeeId, RegularizationStatus regularizationStatus, Pageable pageable);

    boolean existsByEmployee_IdAndAttendanceDateAndRegularizationStatus(Long employeeId, LocalDate attendanceDate, RegularizationStatus regularizationStatus);

    Page<AttendanceRegularization> findByAttendanceDateBetween(LocalDate startDate, LocalDate endDate, Pageable pageable);

    Optional<AttendanceRegularization> findByIdAndEmployee_Id(Long id, Long employeeId);

    Page<AttendanceRegularization> findByRegularizationStatusAndAttendanceDateBetween(RegularizationStatus regularizationStatus, LocalDate startDate, LocalDate endDate, Pageable pageable);


}
