package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AuditAction;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public record AuditLogQuery(
        AuditAction action,
        AuditAction.EntityType entityType,
        Long entityId,
        Long actorUserId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
        Integer page,
        Integer size
) {
}
