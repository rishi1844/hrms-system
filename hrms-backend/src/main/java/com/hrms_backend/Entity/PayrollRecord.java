package com.hrms_backend.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "payroll_records",
        uniqueConstraints = @UniqueConstraint(name = "uk_payroll_employee_period",
                columnNames = {"employee_id", "period_start"}),
        indexes = @Index(name = "ix_payroll_period_id", columnList = "period_start, id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PayrollRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_payroll_employee"))
    private Employee employee;

    @Column(name = "period_start", nullable = false, updatable = false)
    private LocalDate periodStart;

    @Column(nullable = false, length = 3, updatable = false)
    private String currency;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal baseSalary;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal additionalEarnings;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal deductions;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal grossEarnings;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal netPayable;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 16)
    @Setter
    private PayrollStatus status = PayrollStatus.CALCULATED;

    @Setter
    private Long approvedBy;

    @Setter
    private LocalDateTime approvedAt;

    @Setter
    private Long finalizedBy;

    @Setter
    private LocalDateTime finalizedAt;

    @Embedded
    private PayrollEmployeeSnapshot employeeSnapshot;

    @Setter
    private Long simulatedBy;

    @Setter
    private LocalDateTime simulatedAt;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Version
    @Column(nullable = false)
    private Long version;

    public PayrollRecord(Employee employee, LocalDate periodStart, String currency, LocalDateTime createdAt) {
        this.employee = employee;
        this.periodStart = periodStart;
        this.currency = currency;
        this.createdAt = createdAt;
    }

    public void setAmounts(BigDecimal baseSalary, BigDecimal additionalEarnings, BigDecimal deductions,
                           BigDecimal grossEarnings, BigDecimal netPayable) {
        this.baseSalary = baseSalary;
        this.additionalEarnings = additionalEarnings;
        this.deductions = deductions;
        this.grossEarnings = grossEarnings;
        this.netPayable = netPayable;
    }

    public void captureFinalization(Long actorId, LocalDateTime timestamp) {
        this.employeeSnapshot = PayrollEmployeeSnapshot.from(employee);
        this.finalizedBy = actorId;
        this.finalizedAt = timestamp;
    }
}
