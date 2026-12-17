package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeDocumentDto.Decision;
import com.hrms_backend.DTO.EmployeeDocumentDto.Metadata;
import com.hrms_backend.DTO.EmployeeProfileDto.*;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.EmployeeDocument;
import com.hrms_backend.Service.EmergencyContactService;
import com.hrms_backend.Service.EmployeeDocumentService;
import com.hrms_backend.Service.EmployeeProfileService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/hr/employee-profiles")
public class HREmployeeProfileController {

    private final EmployeeProfileService profileService;
    private final EmergencyContactService contactService;
    private final EmployeeDocumentService documentService;

    public HREmployeeProfileController(EmployeeProfileService profileService, EmergencyContactService contactService,
                                       EmployeeDocumentService documentService) {
        this.profileService = profileService;
        this.contactService = contactService;
        this.documentService = documentService;
    }

    @GetMapping("/{employeeId}")
    public Profile profile(@PathVariable Long employeeId) {
        return profileService.get(employeeId, photoUrl(employeeId));
    }

    @PutMapping("/{employeeId}")
    public Profile updateProfile(@PathVariable Long employeeId, @Valid @RequestBody HrUpdate request,
                                 Principal principal) {
        return profileService.updateAsHr(employeeId, request, photoUrl(employeeId), principal.getName());
    }

    @PutMapping(path = "/{employeeId}/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Profile uploadPhoto(@PathVariable Long employeeId, @RequestPart("file") MultipartFile file) {
        return profileService.uploadPhoto(employeeId, file, photoUrl(employeeId));
    }

    @GetMapping("/{employeeId}/photo")
    public ResponseEntity<byte[]> photo(@PathVariable Long employeeId) {
        return EmployeeFileResponses.file(profileService.getPhoto(employeeId), true);
    }

    @GetMapping("/change-requests")
    public PagedModel<Change> changes(@RequestParam(defaultValue = "PENDING") ApprovalStatus status,
                                     @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(profileService.getReviewQueue(status, pageable));
    }

    @PostMapping("/change-requests/{id}/decision")
    public Change decideChange(Principal principal, @PathVariable Long id, @Valid @RequestBody ChangeDecision request) {
        return profileService.decideChange(id, request, principal.getName());
    }

    @GetMapping("/{employeeId}/emergency-contacts")
    public List<Contact> contacts(@PathVariable Long employeeId) {
        return contactService.list(employeeId);
    }

    @GetMapping("/{employeeId}/bank-details")
    public Bank bankDetails(@PathVariable Long employeeId) {
        return profileService.getBankDetails(employeeId);
    }

    @PutMapping("/{employeeId}/bank-details")
    public Bank updateBankDetails(@PathVariable Long employeeId, @Valid @RequestBody BankUpdate request) {
        return profileService.updateBankDetails(employeeId, request);
    }

    @GetMapping("/documents")
    public PagedModel<Metadata> documentQueue(@RequestParam(defaultValue = "PENDING") EmployeeDocument.Status status,
                                            @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(documentService.getReviewQueue(status, pageable));
    }

    @GetMapping("/{employeeId}/documents")
    public PagedModel<Metadata> documents(@PathVariable Long employeeId, @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(documentService.list(employeeId, pageable));
    }

    @GetMapping("/{employeeId}/documents/{id}")
    public Metadata document(@PathVariable Long employeeId, @PathVariable Long id) {
        return documentService.get(employeeId, id);
    }

    @GetMapping("/{employeeId}/documents/{id}/download")
    public ResponseEntity<byte[]> download(@PathVariable Long employeeId, @PathVariable Long id) {
        return EmployeeFileResponses.file(documentService.download(employeeId, id), false);
    }

    @PostMapping("/{employeeId}/documents/{id}/decision")
    public Metadata decideDocument(Principal principal, @PathVariable Long employeeId, @PathVariable Long id,
                                   @Valid @RequestBody Decision request) {
        return documentService.review(employeeId, id, request, principal.getName());
    }

    @DeleteMapping("/{employeeId}/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long employeeId, @PathVariable Long id) {
        documentService.delete(employeeId, id);
    }

    private String photoUrl(Long employeeId) {
        return "/hr/employee-profiles/" + employeeId + "/photo";
    }
}
