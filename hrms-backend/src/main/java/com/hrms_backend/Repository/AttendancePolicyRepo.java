package com.hrms_backend.Repository;

import com.hrms_backend.Entity.AttendancePolicy;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendancePolicyRepo
        extends JpaRepository<AttendancePolicy, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(
            String name,
            Long id
    );

    Page<AttendancePolicy> findByActive(
            Boolean active,
            Pageable pageable
    );
}