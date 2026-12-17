package com.hrms_backend.DTO;

import com.hrms_backend.Entity.EmploymentStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class EmpRes {

    private Long id;
    private Long userId;
    private String employeeCode;

    private String name;
    private String email;

    private Long departmentId;
    private String departmentName;

    private Long managerId;
    private String managerName;

    private String designation;
    private LocalDate joinDate;
    private String phoneNumber;
    private String address;

    private Boolean enabled;
    private EmploymentStatus employmentStatus;
    private LocalDate resignationDate;
    private LocalDate lastWorkingDate;
    private LocalDateTime exitedAt;
}
