package com.hrms_backend.DTO;

import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.EmploymentStatus;
import com.hrms_backend.Entity.ProfileChangeRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class EmployeeProfileDto {

    private EmployeeProfileDto() {
    }

    public enum DirectoryStatus { ACTIVE, INACTIVE }

    public record PersonalUpdate(
            @NotBlank @Pattern(regexp = "[0-9]{10}", message = "Use a 10-digit phone number") String phoneNumber,
            @Email @Size(max = 150) String personalEmail,
            @Size(max = 40) String gender,
            @NotBlank @Size(max = 200) String currentAddress,
            @Size(max = 200) String permanentAddress
    ) {
    }

    public record HrUpdate(
            @NotBlank @Size(max = 100) String name,
            LocalDate dateOfBirth,
            @NotNull @Valid PersonalUpdate personal
    ) {
    }

    public record DepartmentRef(Long id, String name) {
    }

    public record ManagerRef(Long employeeId, String employeeCode, String name) {
    }

    public record ShiftRef(Long id, String name, LocalTime startTime, LocalTime endTime,
                           LocalDate effectiveFrom, LocalDate effectiveTo) {
    }

    public record Profile(Long employeeId, String employeeCode, String name, String officialEmail,
                          String personalEmail, String phoneNumber, LocalDate dateOfBirth, String gender,
                          String photoUrl, String currentAddress, String permanentAddress,
                          DepartmentRef department, String designation, ManagerRef reportingManager,
                          LocalDate joiningDate, EmploymentStatus employmentStatus, LocalDate resignationDate,
                          LocalDate lastWorkingDate, ShiftRef assignedShift) {
    }

    public record ContactUpdate(@NotBlank @Size(max = 100) String name,
                                @NotBlank @Size(max = 50) String relationship,
                                @NotBlank @Pattern(regexp = "[+]?[0-9]{7,14}", message = "Use 7 to 14 digits, optionally starting with +")
                                String phoneNumber) {
    }

    public record Contact(Long id, String name, String relationship, String phoneNumber, boolean primary) {
    }

    public record BankUpdate(
            @NotBlank @Size(max = 100) String accountHolderName,
            @NotBlank @Size(max = 100) String bankName,
            @NotBlank @Pattern(regexp = "[0-9]{8,18}", message = "Use an 8 to 18 digit account number") String accountNumber,
            @NotBlank @Pattern(regexp = "[A-Za-z]{4}0[A-Za-z0-9]{6}", message = "Use an 11-character IFSC code")
            String ifscCode
    ) {
        @Override
        public String toString() {
            return "BankUpdate[redacted]";
        }
    }

    public record Bank(String accountHolderName, String bankName, String maskedAccountNumber, String ifscCode) {
    }

    public record ChangeSubmission(@NotNull ProfileChangeRequest.Field field,
                                   @NotBlank @Size(max = 100) String newValue) {
    }

    public record ChangeDecision(@NotNull ApprovalStatus status, @Size(max = 500) String reason) {
    }

    public record Change(Long id, Long employeeId, ProfileChangeRequest.Field field, String previousValue,
                         String proposedValue, ApprovalStatus status, LocalDateTime submittedAt,
                         LocalDateTime decidedAt, Long decidedBy, String rejectionReason) {
    }
}
