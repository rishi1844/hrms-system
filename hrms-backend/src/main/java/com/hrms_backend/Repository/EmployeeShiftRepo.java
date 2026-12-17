package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmployeeShift;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EmployeeShiftRepo extends JpaRepository<EmployeeShift, Long> {

    Page<EmployeeShift> findByEmployee_Id(Long employeeId, Pageable pageable);

    Page<EmployeeShift> findByShift_Id(Long shiftId, Pageable pageable);

    boolean existsByShift_Id(Long shiftId);

    @Query("""
            SELECT es FROM EmployeeShift es
            WHERE es.employee.id = :employeeId
            AND es.effectiveFrom <= :date
            AND (
                es.effectiveTo IS NULL
                OR es.effectiveTo >= :date
            )
            """)
    Optional<EmployeeShift> findEffectiveShift(@Param("employeeId") Long employeeId, @Param("date") LocalDate date);

    @Query("""
            SELECT COUNT(es)
            FROM EmployeeShift es
            WHERE es.employee.id = :employeeId
            AND es.effectiveFrom <= :endDate
            AND (
                es.effectiveTo IS NULL
                OR es.effectiveTo >= :startDate
            )
            """)
    long countOverlappingAssignments(@Param("employeeId") Long employeeId, @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    @Query("""
        SELECT DISTINCT es.employee.id
        FROM EmployeeShift es
        WHERE es.effectiveFrom <= :date
        AND (
            es.effectiveTo IS NULL
            OR es.effectiveTo >= :date
        )
        AND es.employee.joinDate <= :date
        AND (es.employee.lastWorkingDate IS NULL OR es.employee.lastWorkingDate >= :date)
        AND (es.employee.user.enabled = true OR es.employee.exitedAt IS NOT NULL)
        ORDER BY es.employee.id
        """)
    List<Long> findAssignedEmployeeIds(
            @Param("date") LocalDate date
    );


}
