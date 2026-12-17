package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "employee_emergency_contacts", indexes = @Index(name = "ix_contact_employee", columnList = "employee_id"))
@Getter
@Setter
public class EmergencyContact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_employee_contact_employee"))
    private Employee employee;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 50)
    private String relationship;

    @Column(nullable = false, length = 15)
    private String phoneNumber;

    @Column(nullable = false)
    private boolean primaryContact;
}
