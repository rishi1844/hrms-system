package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "employee_profiles")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmployeeProfile {

    @Id
    private Long id;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", foreignKey = @ForeignKey(name = "fk_employee_profile_employee"))
    private Employee employee;

    @Column(length = 150)
    private String personalEmail;

    private LocalDate dateOfBirth;

    @Column(length = 40)
    private String gender;

    @Column(length = 200)
    private String permanentAddress;

    @Column(length = 36)
    private String photoKey;

    @Column(length = 15)
    private String photoContentType;

    public EmployeeProfile(Employee employee) {
        this.employee = employee;
    }
}
