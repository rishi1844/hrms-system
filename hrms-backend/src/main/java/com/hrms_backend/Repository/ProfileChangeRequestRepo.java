package com.hrms_backend.Repository;

import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.ProfileChangeRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProfileChangeRequestRepo extends JpaRepository<ProfileChangeRequest, Long> {

    long countByStatus(ApprovalStatus status);

    boolean existsByEmployee_IdAndFieldAndStatus(Long employeeId, ProfileChangeRequest.Field field, ApprovalStatus status);

    Page<ProfileChangeRequest> findByEmployee_Id(Long employeeId, Pageable pageable);

    Page<ProfileChangeRequest> findByStatus(ApprovalStatus status, Pageable pageable);

    @Query("select request.employee.id from ProfileChangeRequest request where request.id = :id")
    Optional<Long> findEmployeeId(Long id);
}
