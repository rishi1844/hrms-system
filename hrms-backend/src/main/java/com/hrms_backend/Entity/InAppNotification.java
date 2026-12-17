package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "in_app_notifications",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_recipient_event",
                columnNames = {"recipient_id", "event_key"}),
        indexes = {
                @Index(name = "ix_notification_recipient_created", columnList = "recipient_id, created_at, id"),
                @Index(name = "ix_notification_recipient_read", columnList = "recipient_id, read_at")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InAppNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_notification_recipient"))
    private User recipient;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 48, updatable = false)
    private NotificationType type;

    @Column(nullable = false, updatable = false)
    private Long referenceId;

    @Column(name = "event_key", nullable = false, length = 100, updatable = false)
    private String eventKey;

    @Column(nullable = false, length = 500, updatable = false)
    private String message;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    public InAppNotification(User recipient, NotificationType type, Long referenceId, String eventKey, String message,
                             LocalDateTime createdAt) {
        this.recipient = recipient;
        this.type = type;
        this.referenceId = referenceId;
        this.eventKey = eventKey;
        this.message = message;
        this.createdAt = createdAt;
    }
}
