package com.hrms_backend.DTO;

import com.hrms_backend.Entity.EmployeeDocument;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class EmployeeDocumentDto {

    private EmployeeDocumentDto() {
    }

    public record Metadata(Long id, Long employeeId, EmployeeDocument.Type type, String fileName, String contentType,
                           long sizeBytes, EmployeeDocument.Status status, LocalDateTime uploadedAt,
                           LocalDateTime reviewedAt, Long reviewedBy, String rejectionReason) {
    }

    public record Decision(@NotNull EmployeeDocument.Status status, @Size(max = 500) String reason) {
    }

    public record Download(String fileName, String contentType, byte[] content) {
    }
}
