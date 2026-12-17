package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "employee_employment_history",
        indexes = @Index(name = "ix_employment_history_employee_id", columnList = "employee_id, id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmploymentHistory {

    public enum Event {
        BASELINE_RECORDED, ONBOARDED, EMPLOYMENT_UPDATED, ACTIVATED, DEACTIVATED,
        RESIGNATION_RECORDED, RESIGNATION_WITHDRAWN, EXITED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_employment_history_employee"))
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 24, updatable = false)
    private Event event;

    @Column(nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    @Column(nullable = false, updatable = false)
    private Long recordedByUserId;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16, updatable = false)
    private EmploymentStatus status;

    @Column(nullable = false, length = 20, updatable = false)
    private String employeeCode;

    @Column(nullable = false, updatable = false)
    private Long departmentId;

    @Column(nullable = false, length = 100, updatable = false)
    private String departmentName;

    @Column(nullable = false, length = 50, updatable = false)
    private String designation;

    @Column(updatable = false)
    private Long managerId;

    @Column(length = 100, updatable = false)
    private String managerName;

    @Column(nullable = false, updatable = false)
    private LocalDate joinDate;

    @Column(updatable = false)
    private LocalDate resignationDate;

    @Column(updatable = false)
    private LocalDate lastWorkingDate;

    public EmploymentHistory(Employee employee, Event event, LocalDateTime recordedAt, Long recordedByUserId) {
        this.employee = employee;
        this.event = event;
        this.recordedAt = recordedAt;
        this.recordedByUserId = recordedByUserId;
        this.status = employee.employmentStatusOn(recordedAt.toLocalDate());
        this.employeeCode = employee.getEmployeeCode();
        this.departmentId = employee.getDepartment().getId();
        this.departmentName = employee.getDepartment().getName();
        this.designation = employee.getDesignation();
        this.joinDate = employee.getJoinDate();
        this.resignationDate = employee.getResignationDate();
        this.lastWorkingDate = employee.getLastWorkingDate();
        if (employee.getManager() != null) {
            this.managerId = employee.getManager().getId();
            this.managerName = employee.getManager().getUser().getName();
        }
    }
}
