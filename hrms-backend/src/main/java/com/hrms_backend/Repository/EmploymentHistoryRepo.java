package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmploymentHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmploymentHistoryRepo extends JpaRepository<EmploymentHistory, Long> {

    boolean existsByEmployee_Id(Long employeeId);

    Page<EmploymentHistory> findByEmployee_Id(Long employeeId, Pageable pageable);
}
