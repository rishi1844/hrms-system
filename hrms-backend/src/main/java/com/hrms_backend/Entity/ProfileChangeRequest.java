package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "employee_profile_requests", indexes = {
        @Index(name = "ix_profile_request_employee", columnList = "employee_id, id"),
        @Index(name = "ix_profile_request_status", columnList = "status, id")
})
@Getter
@Setter
public class ProfileChangeRequest {

    public enum Field { NAME, DATE_OF_BIRTH }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_profile_request_employee"))
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "profile_field", nullable = false, length = 20)
    private Field field;

    @Column(length = 100)
    private String previousValue;

    @Column(nullable = false, length = 100)
    private String proposedValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ApprovalStatus status = ApprovalStatus.PENDING;

    @Column(nullable = false)
    private LocalDateTime submittedAt;

    private LocalDateTime decidedAt;

    private Long decidedBy;

    @Column(length = 500)
    private String rejectionReason;
}
