package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "employee_bank_details")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmployeeBankDetails {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "fk_employee_bank_employee"))
    private Employee employee;

    @Column(nullable = false, length = 100)
    private String accountHolderName;

    @Column(nullable = false, length = 100)
    private String bankName;

    @Column(nullable = false, length = 4)
    private String accountLastFour;

    @Column(nullable = false, length = 11)
    private String ifscCode;

    public EmployeeBankDetails(Employee employee) {
        this.employee = employee;
    }
}
