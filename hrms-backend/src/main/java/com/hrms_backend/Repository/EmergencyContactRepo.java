package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmergencyContactRepo extends JpaRepository<EmergencyContact, Long> {

    List<EmergencyContact> findByEmployee_IdOrderByIdAsc(Long employeeId);

    Optional<EmergencyContact> findByIdAndEmployee_Id(Long id, Long employeeId);
}
