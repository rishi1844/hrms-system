package com.hrms_backend.Service;

import com.hrms_backend.DTO.EmployeeDirectoryRes;
import com.hrms_backend.DTO.EmployeeDocumentDto.Download;
import com.hrms_backend.DTO.EmployeeProfileDto.*;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.EmployeeBankDetails;
import com.hrms_backend.Entity.EmployeeProfile;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.ProfileChangeRequest;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.EmployeeBankDetailsRepo;
import com.hrms_backend.Repository.EmployeeProfileRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.EmployeeShiftRepo;
import com.hrms_backend.Repository.ProfileChangeRequestRepo;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class EmployeeProfileService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final EmployeeRepo employeeRepo;
    private final EmployeeProfileRepo profileRepo;
    private final EmployeeShiftRepo shiftRepo;
    private final EmployeeBankDetailsRepo bankRepo;
    private final ProfileChangeRequestRepo changeRepo;
    private final UserRepository userRepo;
    private final EmployeeFileStorage storage;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public EmployeeProfileService(EmployeeRepo employeeRepo, EmployeeProfileRepo profileRepo,
                                  EmployeeShiftRepo shiftRepo, EmployeeBankDetailsRepo bankRepo,
                                  ProfileChangeRequestRepo changeRepo, UserRepository userRepo,
                                  EmployeeFileStorage storage, NotificationService notifications,
                                  AuditLogService auditLogs) {
        this.employeeRepo = employeeRepo;
        this.profileRepo = profileRepo;
        this.shiftRepo = shiftRepo;
        this.bankRepo = bankRepo;
        this.changeRepo = changeRepo;
        this.userRepo = userRepo;
        this.storage = storage;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    public Long ownEmployeeId(String email) {
        return employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    public Profile get(Long employeeId, String photoUrl) {
        return get(employeeId, photoUrl, LocalDate.now(BUSINESS_ZONE));
    }

    Profile get(Long employeeId, String photoUrl, LocalDate shiftDate) {
        Employee employee = employeeRepo.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        return toProfile(employee, getProfileOrNew(employee), photoUrl, shiftDate);
    }

    @Transactional
    public Profile updatePersonal(Long employeeId, PersonalUpdate request, String photoUrl) {
        Employee employee = lockEmployee(employeeId);
        EmployeeProfile profile = getProfileOrNew(employee);
        applyPersonal(employee, profile, request);
        profileRepo.save(profile);
        return toProfile(employee, profile, photoUrl, LocalDate.now(BUSINESS_ZONE));
    }

    @Transactional
    public Profile updateAsHr(Long employeeId, HrUpdate request, String photoUrl, String actorEmail) {
        Employee employee = lockEmployee(employeeId);
        validateBirthDate(employee, request.dateOfBirth());
        EmployeeProfile profile = getProfileOrNew(employee);
        employee.getUser().setName(request.name().strip());
        profile.setDateOfBirth(request.dateOfBirth());
        applyPersonal(employee, profile, request.personal());
        profileRepo.save(profile);
        auditLogs.recordForEmail(AuditAction.EMPLOYEE_PROFILE_UPDATED, employeeId, actorEmail);
        return toProfile(employee, profile, photoUrl, LocalDate.now(BUSINESS_ZONE));
    }

    @Transactional
    public Profile uploadPhoto(Long employeeId, MultipartFile upload, String photoUrl) {
        Employee employee = lockEmployee(employeeId);
        EmployeeProfile profile = getProfileOrNew(employee);
        String oldPhoto = profile.getPhotoKey();
        EmployeeFileStorage.StoredFile file = storage.store(upload, true);
        profile.setPhotoKey(file.key());
        profile.setPhotoContentType(file.contentType());
        profileRepo.save(profile);
        if (oldPhoto != null) {
            storage.deleteAfterCommit(oldPhoto);
        }
        return toProfile(employee, profile, photoUrl, LocalDate.now(BUSINESS_ZONE));
    }

    public Download getPhoto(Long employeeId) {
        EmployeeProfile profile = profileRepo.findById(employeeId).filter(item -> item.getPhotoKey() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Profile photo not found"));
        String extension = "image/png".equals(profile.getPhotoContentType()) ? "png" : "jpg";
        return storage.read(profile.getPhotoKey(), "profile." + extension, profile.getPhotoContentType());
    }

    public Bank getBankDetails(Long employeeId) {
        return bankRepo.findById(employeeId).map(this::toBank)
                .orElseThrow(() -> new ResourceNotFoundException("Bank details not found"));
    }

    @Transactional
    public Bank updateBankDetails(Long employeeId, BankUpdate request) {
        Employee employee = lockEmployee(employeeId);
        EmployeeBankDetails bank = bankRepo.findById(employeeId).orElseGet(() -> new EmployeeBankDetails(employee));
        bank.setAccountHolderName(request.accountHolderName().strip());
        bank.setBankName(request.bankName().strip());
        bank.setIfscCode(request.ifscCode().toUpperCase(Locale.ROOT));
        String number = request.accountNumber();
        bank.setAccountLastFour(number.substring(number.length() - 4));
        return toBank(bankRepo.save(bank));
    }

    @Transactional
    public Change requestChange(Long employeeId, ChangeSubmission submission) {
        Employee employee = lockEmployee(employeeId);
        EmployeeProfile profile = getProfileOrNew(employee);
        String newValue = submission.newValue().strip();
        if (submission.field() == ProfileChangeRequest.Field.DATE_OF_BIRTH) {
            newValue = parseBirthDate(employee, newValue).toString();
        }
        String previous = fieldValue(employee, profile, submission.field());
        if (Objects.equals(newValue, previous)) {
            throw new BadRequestException("The proposed value matches the current value");
        }
        if (changeRepo.existsByEmployee_IdAndFieldAndStatus(employeeId, submission.field(), ApprovalStatus.PENDING)) {
            throw new ResourceConflictException("This field already has a pending change request");
        }

        ProfileChangeRequest change = new ProfileChangeRequest();
        change.setEmployee(employee);
        change.setField(submission.field());
        change.setPreviousValue(previous);
        change.setProposedValue(newValue);
        change.setSubmittedAt(now());
        return toChange(changeRepo.save(change));
    }

    public Page<Change> getChanges(Long employeeId, Pageable pageable) {
        return changeRepo.findByEmployee_Id(employeeId, newestFirst(pageable)).map(this::toChange);
    }

    public Page<Change> getReviewQueue(ApprovalStatus status, Pageable pageable) {
        return changeRepo.findByStatus(status, newestFirst(pageable)).map(this::toChange);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Change decideChange(Long requestId, ChangeDecision decision, String operatorEmail) {
        String rejectionReason = reasonForDecision(decision);
        Long employeeId = changeRepo.findEmployeeId(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile change request not found"));
        Employee employee = lockEmployee(employeeId);
        ProfileChangeRequest change = changeRepo.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile change request not found"));
        if (change.getStatus() != ApprovalStatus.PENDING) {
            throw new ResourceConflictException("Profile change request has already been decided");
        }
        if (decision.status() == ApprovalStatus.APPROVED) {
            EmployeeProfile profile = getProfileOrNew(employee);
            if (!Objects.equals(change.getPreviousValue(), fieldValue(employee, profile, change.getField()))) {
                throw new ResourceConflictException("The profile changed after this request was submitted");
            }
            switch (change.getField()) {
                case NAME -> employee.getUser().setName(change.getProposedValue());
                case DATE_OF_BIRTH -> {
                    profile.setDateOfBirth(parseBirthDate(employee, change.getProposedValue()));
                    profileRepo.save(profile);
                }
            }
        }
        change.setStatus(decision.status());
        change.setRejectionReason(rejectionReason);
        change.setDecidedAt(now());
        Long actor = userRepo.findByEmail(operatorEmail).map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Profile reviewer not found"));
        change.setDecidedBy(actor);
        boolean approved = decision.status() == ApprovalStatus.APPROVED;
        notifications.record(employee.getUser(), approved
                ? NotificationType.PROFILE_UPDATE_APPROVED : NotificationType.PROFILE_UPDATE_REJECTED, change.getId());
        auditLogs.record(approved ? AuditAction.PROFILE_UPDATE_APPROVED : AuditAction.PROFILE_UPDATE_REJECTED,
                change.getId(), actor);
        return toChange(change);
    }

    public Page<EmployeeDirectoryRes> searchDirectory(String search, Long departmentId, String designation,
                                                     DirectoryStatus status, Pageable pageable) {
        String pattern = lowerOrNull(search);
        if (pattern != null) {
            pattern = "%" + pattern.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        }
        Boolean enabled = status == null ? null : status == DirectoryStatus.ACTIVE;
        return employeeRepo.searchDirectory(pattern, departmentId, lowerOrNull(designation), enabled,
                PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100), Sort.by("id")));
    }

    private Pageable newestFirst(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), 100),
                Sort.by(Sort.Direction.DESC, "id"));
    }

    private Employee lockEmployee(Long employeeId) {
        return employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    private EmployeeProfile getProfileOrNew(Employee employee) {
        return profileRepo.findById(employee.getId()).orElseGet(() -> new EmployeeProfile(employee));
    }

    private void applyPersonal(Employee employee, EmployeeProfile profile, PersonalUpdate request) {
        employee.setPhoneNumber(request.phoneNumber());
        employee.setAddress(request.currentAddress().strip());
        profile.setPersonalEmail(trimToNull(request.personalEmail()));
        profile.setGender(trimToNull(request.gender()));
        profile.setPermanentAddress(trimToNull(request.permanentAddress()));
    }

    private String fieldValue(Employee employee, EmployeeProfile profile, ProfileChangeRequest.Field field) {
        return switch (field) {
            case NAME -> employee.getUser().getName();
            case DATE_OF_BIRTH -> Objects.toString(profile.getDateOfBirth(), null);
        };
    }

    private LocalDate parseBirthDate(Employee employee, String value) {
        try {
            LocalDate date = LocalDate.parse(value);
            validateBirthDate(employee, date);
            return date;
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Date of birth must use YYYY-MM-DD");
        }
    }

    private void validateBirthDate(Employee employee, LocalDate date) {
        if (date != null && (date.getYear() < 1900 || !date.isBefore(LocalDate.now(BUSINESS_ZONE))
                || !date.isBefore(employee.getJoinDate()))) {
            throw new BadRequestException("Date of birth must be in the past and before the joining date, from 1900 onward");
        }
    }

    private String reasonForDecision(ChangeDecision decision) {
        if (decision.status() == ApprovalStatus.PENDING) {
            throw new BadRequestException("Decision must be APPROVED or REJECTED");
        }
        if (decision.status() == ApprovalStatus.APPROVED) {
            return null;
        }
        String reason = trimToNull(decision.reason());
        if (reason == null) {
            throw new BadRequestException("Rejection reason is required");
        }
        return reason;
    }

    private Profile toProfile(Employee employee, EmployeeProfile profile, String photoUrl, LocalDate shiftDate) {
        Employee manager = employee.getManager();
        ManagerRef reportingManager = manager == null ? null :
                new ManagerRef(manager.getId(), manager.getEmployeeCode(), manager.getUser().getName());
        ShiftRef shift = shiftRepo.findEffectiveShift(employee.getId(), shiftDate)
                .map(assignment -> new ShiftRef(assignment.getShift().getId(), assignment.getShift().getName(),
                        assignment.getShift().getStartTime(), assignment.getShift().getEndTime(),
                        assignment.getEffectiveFrom(), assignment.getEffectiveTo())).orElse(null);
        return new Profile(employee.getId(), employee.getEmployeeCode(), employee.getUser().getName(),
                employee.getUser().getEmail(), profile.getPersonalEmail(), employee.getPhoneNumber(),
                profile.getDateOfBirth(), profile.getGender(), profile.getPhotoKey() == null ? null : photoUrl,
                employee.getAddress(), profile.getPermanentAddress(),
                new DepartmentRef(employee.getDepartment().getId(), employee.getDepartment().getName()),
                employee.getDesignation(), reportingManager, employee.getJoinDate(),
                employee.employmentStatusOn(shiftDate), employee.getResignationDate(), employee.getLastWorkingDate(), shift);
    }

    private Bank toBank(EmployeeBankDetails bank) {
        return new Bank(bank.getAccountHolderName(), bank.getBankName(), "****" + bank.getAccountLastFour(),
                bank.getIfscCode());
    }

    private Change toChange(ProfileChangeRequest change) {
        return new Change(change.getId(), change.getEmployee().getId(), change.getField(), change.getPreviousValue(),
                change.getProposedValue(), change.getStatus(), change.getSubmittedAt(), change.getDecidedAt(),
                change.getDecidedBy(), change.getRejectionReason());
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private String lowerOrNull(String value) {
        String normalized = trimToNull(value);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
    }
}
