package com.hrms_backend.Repository;

import com.hrms_backend.DTO.AuditLogRes;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDateTime;

public interface AuditLogRepo extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog entry);

    @Query("""
            select new com.hrms_backend.DTO.AuditLogRes(
                a.id, a.action, a.entityType, a.entityId, a.actor.id, a.occurredAt, a.description)
            from AuditLog a
            where (:action is null or a.action = :action)
              and (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:actorUserId is null or a.actor.id = :actorUserId)
              and (:fromTime is null or a.occurredAt >= :fromTime)
              and (:toTime is null or a.occurredAt <= :toTime)
            """)
    Page<AuditLogRes> search(AuditAction action, AuditAction.EntityType entityType, Long entityId,
                            Long actorUserId, LocalDateTime fromTime, LocalDateTime toTime, Pageable pageable);
}
