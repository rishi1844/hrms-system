package com.hrms_backend.Service;

import com.hrms_backend.DTO.AuditLogQuery;
import com.hrms_backend.DTO.AuditLogRes;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.AuditLog;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.AuditLogRepo;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Service
@Transactional(readOnly = true)
public class AuditLogService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final LocalTime LAST_MICROSECOND = LocalTime.MAX.truncatedTo(ChronoUnit.MICROS);

    private final AuditLogRepo auditLogs;
    private final UserRepository users;

    public AuditLogService(AuditLogRepo auditLogs, UserRepository users) {
        this.auditLogs = auditLogs;
        this.users = users;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(AuditAction action, Long entityId, Long actorUserId) {
        save(action, entityId, users.getReferenceById(actorUserId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordForEmail(AuditAction action, Long entityId, String actorEmail) {
        User actor = users.findByEmail(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Audit actor not found"));
        save(action, entityId, actor);
    }

    public Page<AuditLogRes> list(AuditLogQuery query) {
        int page = query.page() == null ? 0 : query.page();
        int size = query.size() == null ? 20 : query.size();
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new BadRequestException("Use a non-negative page and a size between 1 and 100 within the audit range");
        }
        if ((query.actorUserId() != null && query.actorUserId() <= 0)
                || (query.entityId() != null && query.entityId() <= 0)) {
            throw new BadRequestException("Actor and entity IDs must be positive");
        }
        LocalDate from = query.from();
        LocalDate to = query.to();
        if (isOutsideDateRange(from) || isOutsideDateRange(to)
                || (from != null && to != null && from.isAfter(to))) {
            throw new BadRequestException("Use ordered dates within years 1000 to 9999");
        }

        return auditLogs.search(query.action(), query.entityType(), query.entityId(), query.actorUserId(),
                from == null ? null : from.atStartOfDay(), to == null ? null : to.atTime(LAST_MICROSECOND),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "occurredAt", "id")));
    }

    private boolean isOutsideDateRange(LocalDate date) {
        return date != null && (date.getYear() < 1000 || date.getYear() > 9999);
    }

    private void save(AuditAction action, Long entityId, User actor) {
        LocalDateTime occurredAt = LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
        auditLogs.save(new AuditLog(action, entityId, actor, occurredAt));
    }
}
