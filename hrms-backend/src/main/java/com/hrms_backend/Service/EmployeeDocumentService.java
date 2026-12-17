package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeDocumentDto.Decision;
import com.hrms_backend.DTO.EmployeeDocumentDto.Download;
import com.hrms_backend.DTO.EmployeeDocumentDto.Metadata;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.EmployeeDocument;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.EmployeeDocumentRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Service
@Transactional(readOnly = true)
public class EmployeeDocumentService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final EmployeeRepo employeeRepo;
    private final EmployeeDocumentRepo documentRepo;
    private final UserRepository userRepo;
    private final EmployeeFileStorage storage;
    private final NotificationService notifications;

    public EmployeeDocumentService(EmployeeRepo employeeRepo, EmployeeDocumentRepo documentRepo, UserRepository userRepo,
                                   EmployeeFileStorage storage, NotificationService notifications) {
        this.employeeRepo = employeeRepo;
        this.documentRepo = documentRepo;
        this.userRepo = userRepo;
        this.storage = storage;
        this.notifications = notifications;
    }

    @Transactional
    public Metadata upload(Long employeeId, EmployeeDocument.Type type, MultipartFile upload) {
        Employee employee = lockEmployee(employeeId);
        EmployeeFileStorage.StoredFile file = storage.store(upload, false);
        EmployeeDocument document = new EmployeeDocument();
        document.setEmployee(employee);
        document.setType(type);
        document.setFileName(file.fileName());
        document.setContentType(file.contentType());
        document.setSizeBytes(file.sizeBytes());
        document.setStorageKey(file.key());
        document.setUploadedAt(now());
        return toMetadata(documentRepo.save(document));
    }

    public Page<Metadata> list(Long employeeId, Pageable pageable) {
        if (!employeeRepo.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee profile not found");
        }
        return documentRepo.findByEmployee_Id(employeeId, newestFirst(pageable)).map(this::toMetadata);
    }

    public Metadata get(Long employeeId, Long id) {
        return toMetadata(find(employeeId, id));
    }

    public Page<Metadata> getReviewQueue(EmployeeDocument.Status status, Pageable pageable) {
        return documentRepo.findByStatus(status, newestFirst(pageable)).map(this::toMetadata);
    }

    public Download download(Long employeeId, Long id) {
        EmployeeDocument document = find(employeeId, id);
        return storage.read(document.getStorageKey(), document.getFileName(), document.getContentType());
    }

    @Transactional
    public void delete(Long employeeId, Long id) {
        lockEmployee(employeeId);
        EmployeeDocument document = find(employeeId, id);
        if (document.getStatus() == EmployeeDocument.Status.VERIFIED) {
            throw new ResourceConflictException("Verified documents cannot be deleted");
        }
        documentRepo.delete(document);
        storage.deleteAfterCommit(document.getStorageKey());
    }

    @Transactional
    public Metadata review(Long employeeId, Long id, Decision decision, String operatorEmail) {
        Employee employee = lockEmployee(employeeId);
        EmployeeDocument document = find(employeeId, id);
        if (document.getStatus() != EmployeeDocument.Status.PENDING) {
            throw new ResourceConflictException("This document has already been reviewed");
        }
        if (decision.status() == EmployeeDocument.Status.PENDING) {
            throw new BadRequestException("Decision must be VERIFIED or REJECTED");
        }
        if (decision.status() == EmployeeDocument.Status.REJECTED) {
            if (decision.reason() == null || decision.reason().isBlank()) {
                throw new BadRequestException("Rejection reason is required");
            }
            document.setRejectionReason(decision.reason().strip());
        }
        document.setStatus(decision.status());
        document.setReviewedAt(now());
        document.setReviewedBy(userRepo.findByEmail(operatorEmail).map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Document reviewer not found")));
        notifications.record(employee.getUser(), decision.status() == EmployeeDocument.Status.VERIFIED
                ? NotificationType.DOCUMENT_VERIFIED : NotificationType.DOCUMENT_REJECTED, document.getId());
        return toMetadata(document);
    }

    private Employee lockEmployee(Long employeeId) {
        return employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    private EmployeeDocument find(Long employeeId, Long id) {
        return documentRepo.findByIdAndEmployee_Id(id, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee document not found"));
    }

    private Pageable newestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "id"));
    }

    private Metadata toMetadata(EmployeeDocument document) {
        return new Metadata(document.getId(), document.getEmployee().getId(), document.getType(), document.getFileName(),
                document.getContentType(), document.getSizeBytes(), document.getStatus(), document.getUploadedAt(),
                document.getReviewedAt(), document.getReviewedBy(), document.getRejectionReason());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
    }
}
