package com.hrms_backend.Repository;

import com.hrms_backend.Entity.EmployeeBankDetails;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeBankDetailsRepo extends JpaRepository<EmployeeBankDetails, Long> {
}
