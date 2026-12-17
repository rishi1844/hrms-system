package com.hrms_backend.DTO;

import com.hrms_backend.DTO.EmployeeProfileDto.DirectoryStatus;

public record EmployeeDirectoryRes(Long employeeId, String employeeCode, String name,
                                   Long departmentId, String departmentName, String designation,
                                   DirectoryStatus employmentStatus) {

    public EmployeeDirectoryRes(Long employeeId, String employeeCode, String name,
                                Long departmentId, String departmentName, String designation, Boolean enabled) {
        this(employeeId, employeeCode, name, departmentId, departmentName, designation,
                Boolean.TRUE.equals(enabled) ? DirectoryStatus.ACTIVE : DirectoryStatus.INACTIVE);
    }
}
