package com.hrms_backend.Repository;

import java.time.LocalDateTime;

public interface EmployeeActivityRow {

    Long getReferenceId();

    Long getEmployeeId();

    String getEmployeeName();

    LocalDateTime getOccurredAt();
}
