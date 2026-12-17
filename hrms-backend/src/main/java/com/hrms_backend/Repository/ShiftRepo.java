package com.hrms_backend.Repository;

import com.hrms_backend.Entity.Shift;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepo
        extends JpaRepository<Shift, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(
            String name,
            Long id
    );

    boolean existsByAttendancePolicy_Id(Long policyId);

    Page<Shift> findByActive(
            Boolean active,
            Pageable pageable
    );
}