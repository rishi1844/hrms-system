package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmployeeProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeProfileRepo extends JpaRepository<EmployeeProfile, Long> {
}
