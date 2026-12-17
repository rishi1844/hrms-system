package com.hrms_backend.Controller;

import com.hrms_backend.DTO.AuditLogQuery;
import com.hrms_backend.DTO.AuditLogRes;
import com.hrms_backend.Service.AuditLogService;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/hr/audit-logs")
public class HRAuditLogController {

    private final AuditLogService auditLogs;

    public HRAuditLogController(AuditLogService auditLogs) {
        this.auditLogs = auditLogs;
    }

    @GetMapping
    public ResponseEntity<PagedModel<AuditLogRes>> list(@ParameterObject @ModelAttribute AuditLogQuery query) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new PagedModel<>(auditLogs.list(query)));
    }
}
