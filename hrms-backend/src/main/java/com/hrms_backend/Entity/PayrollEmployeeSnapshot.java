package com.hrms_backend.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record PayrollEmployeeSnapshot(
        @Column(name = "payslip_employee_name", length = 100) String name,
        @Column(name = "payslip_employee_code", length = 20) String employeeCode,
        @Column(name = "payslip_department", length = 100) String departmentName,
        @Column(name = "payslip_designation", length = 50) String designation
) {
    public static PayrollEmployeeSnapshot from(Employee employee) {
        return new PayrollEmployeeSnapshot(employee.getUser().getName(), employee.getEmployeeCode(),
                employee.getDepartment().getName(), employee.getDesignation());
    }
}
