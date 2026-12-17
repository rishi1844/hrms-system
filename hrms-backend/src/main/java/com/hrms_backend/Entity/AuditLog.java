package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Immutable
@Table(name = "audit_logs", indexes = {
        @Index(name = "ix_audit_time_id", columnList = "occurred_at, id"),
        @Index(name = "ix_audit_subject", columnList = "entity_type, entity_id, occurred_at, id"),
        @Index(name = "ix_audit_actor", columnList = "actor_user_id, occurred_at, id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 48, updatable = false)
    private AuditAction action;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "entity_type", nullable = false, length = 32, updatable = false)
    private AuditAction.EntityType entityType;

    @Column(name = "entity_id", nullable = false, updatable = false)
    private Long entityId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_audit_actor"))
    private User actor;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    @Column(nullable = false, length = 120, updatable = false)
    private String description;

    public AuditLog(AuditAction action, Long entityId, User actor, LocalDateTime occurredAt) {
        this.action = action;
        this.entityType = action.entityType();
        this.entityId = entityId;
        this.actor = actor;
        this.occurredAt = occurredAt;
        this.description = action.description();
    }
}
