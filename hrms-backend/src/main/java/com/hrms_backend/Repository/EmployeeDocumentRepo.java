package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmployeeDocument;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmployeeDocumentRepo extends JpaRepository<EmployeeDocument, Long> {

    long countByStatus(EmployeeDocument.Status status);

    Page<EmployeeDocument> findByEmployee_Id(Long employeeId, Pageable pageable);

    Page<EmployeeDocument> findByStatus(EmployeeDocument.Status status, Pageable pageable);

    Optional<EmployeeDocument> findByIdAndEmployee_Id(Long id, Long employeeId);
}
