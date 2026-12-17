package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeDirectoryRes;
import com.hrms_backend.DTO.EmployeeDocumentDto.Metadata;
import com.hrms_backend.DTO.EmployeeProfileDto.*;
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
@RequestMapping("/employees")
public class EmployeeProfileController {

    static final String PHOTO_URL = "/employees/me/profile/photo";

    private final EmployeeProfileService profileService;
    private final EmergencyContactService contactService;
    private final EmployeeDocumentService documentService;

    public EmployeeProfileController(EmployeeProfileService profileService, EmergencyContactService contactService,
                                     EmployeeDocumentService documentService) {
        this.profileService = profileService;
        this.contactService = contactService;
        this.documentService = documentService;
    }

    @GetMapping("/me/profile")
    public Profile profile(Principal principal) {
        return profileService.get(employeeId(principal), PHOTO_URL);
    }

    @PutMapping("/me/profile/personal")
    public Profile updatePersonal(Principal principal, @Valid @RequestBody PersonalUpdate request) {
        return profileService.updatePersonal(employeeId(principal), request, PHOTO_URL);
    }

    @PutMapping(path = "/me/profile/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Profile uploadPhoto(Principal principal, @RequestPart("file") MultipartFile file) {
        return profileService.uploadPhoto(employeeId(principal), file, PHOTO_URL);
    }

    @GetMapping("/me/profile/photo")
    public ResponseEntity<byte[]> photo(Principal principal) {
        return EmployeeFileResponses.file(profileService.getPhoto(employeeId(principal)), true);
    }

    @PostMapping("/me/profile/change-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public Change requestChange(Principal principal, @Valid @RequestBody ChangeSubmission request) {
        return profileService.requestChange(employeeId(principal), request);
    }

    @GetMapping("/me/profile/change-requests")
    public PagedModel<Change> changes(Principal principal, @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(profileService.getChanges(employeeId(principal), pageable));
    }

    @GetMapping("/me/emergency-contacts")
    public List<Contact> contacts(Principal principal) {
        return contactService.list(employeeId(principal));
    }

    @PostMapping("/me/emergency-contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public Contact addContact(Principal principal, @Valid @RequestBody ContactUpdate request) {
        return contactService.add(employeeId(principal), request);
    }

    @PutMapping("/me/emergency-contacts/{id}")
    public Contact updateContact(Principal principal, @PathVariable Long id, @Valid @RequestBody ContactUpdate request) {
        return contactService.update(employeeId(principal), id, request);
    }

    @PutMapping("/me/emergency-contacts/{id}/primary")
    public Contact makePrimary(Principal principal, @PathVariable Long id) {
        return contactService.makePrimary(employeeId(principal), id);
    }

    @DeleteMapping("/me/emergency-contacts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteContact(Principal principal, @PathVariable Long id) {
        contactService.delete(employeeId(principal), id);
    }

    @GetMapping("/me/bank-details")
    public Bank bankDetails(Principal principal) {
        return profileService.getBankDetails(employeeId(principal));
    }

    @PutMapping("/me/bank-details")
    public Bank updateBankDetails(Principal principal, @Valid @RequestBody BankUpdate request) {
        return profileService.updateBankDetails(employeeId(principal), request);
    }

    @PostMapping(path = "/me/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Metadata uploadDocument(Principal principal, @RequestParam EmployeeDocument.Type type,
                                   @RequestPart("file") MultipartFile file) {
        return documentService.upload(employeeId(principal), type, file);
    }

    @GetMapping("/me/documents")
    public PagedModel<Metadata> documents(Principal principal, @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(documentService.list(employeeId(principal), pageable));
    }

    @GetMapping("/me/documents/{id}")
    public Metadata document(Principal principal, @PathVariable Long id) {
        return documentService.get(employeeId(principal), id);
    }

    @GetMapping("/me/documents/{id}/download")
    public ResponseEntity<byte[]> download(Principal principal, @PathVariable Long id) {
        return EmployeeFileResponses.file(documentService.download(employeeId(principal), id), false);
    }

    @DeleteMapping("/me/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(Principal principal, @PathVariable Long id) {
        documentService.delete(employeeId(principal), id);
    }

    @GetMapping("/directory")
    public PagedModel<EmployeeDirectoryRes> directory(@RequestParam(required = false) String search,
                                                    @RequestParam(required = false) Long departmentId,
                                                    @RequestParam(required = false) String designation,
                                                    @RequestParam(required = false) DirectoryStatus status,
                                                    @PageableDefault(size = 20) Pageable pageable) {
        return new PagedModel<>(profileService.searchDirectory(search, departmentId, designation, status, pageable));
    }

    private Long employeeId(Principal principal) {
        return profileService.ownEmployeeId(principal.getName());
    }
}
