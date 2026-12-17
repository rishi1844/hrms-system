package com.hrms_backend.DTO;

import com.hrms_backend.Entity.EmploymentHistory;
import com.hrms_backend.Entity.EmploymentStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class EmployeeLifecycleDto {

    private EmployeeLifecycleDto() {
    }

    public record Resignation(@NotNull LocalDate resignationDate, @NotNull LocalDate lastWorkingDate) {
    }

    public record History(Long id, EmploymentHistory.Event event, LocalDateTime recordedAt, Long recordedByUserId,
                          EmploymentStatus employmentStatus, String employeeCode, Long departmentId,
                          String departmentName, String designation, Long managerId, String managerName,
                          LocalDate joinDate, LocalDate resignationDate, LocalDate lastWorkingDate) {
    }
}
