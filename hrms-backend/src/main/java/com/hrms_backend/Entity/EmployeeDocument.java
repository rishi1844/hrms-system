package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "employee_documents",
        uniqueConstraints = @UniqueConstraint(name = "uk_employee_document_storage_key", columnNames = "storage_key"),
        indexes = {
                @Index(name = "ix_document_employee", columnList = "employee_id, id"),
                @Index(name = "ix_document_status", columnList = "status, id")
        })
@Getter
@Setter
public class EmployeeDocument {

    public enum Type { RESUME, IDENTITY_PROOF, EDUCATIONAL_CERTIFICATE, EXPERIENCE_LETTER, OTHER }

    public enum Status { PENDING, VERIFIED, REJECTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_employee_document_employee"))
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private Type type;

    @Column(nullable = false, length = 200)
    private String fileName;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(name = "storage_key", nullable = false, length = 36)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private Status status = Status.PENDING;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    private LocalDateTime reviewedAt;

    private Long reviewedBy;

    @Column(length = 500)
    private String rejectionReason;
}
