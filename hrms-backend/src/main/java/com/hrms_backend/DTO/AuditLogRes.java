package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AuditAction;

import java.time.LocalDateTime;

public record AuditLogRes(Long id, AuditAction action, AuditAction.EntityType entityType, Long entityId,
                          Long actorUserId, LocalDateTime occurredAt, String description) {
}
