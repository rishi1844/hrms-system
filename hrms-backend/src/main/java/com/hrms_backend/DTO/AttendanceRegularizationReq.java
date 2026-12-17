package com.hrms_backend.DTO;

import com.hrms_backend.Entity.RegularizationType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class AttendanceRegularizationReq {

    @NotNull(message = "Attendance date is required")
    @PastOrPresent(
            message = "Attendance date cannot be in the future"
    )
    private LocalDate attendanceDate;

    @NotNull(message = "Regularization type is required")
    private RegularizationType regularizationType;

    private LocalDateTime reqCheckIn;

    private LocalDateTime reqCheckOut;

    @NotBlank(message = "Reason is required")
    @Size(max = 500,
            message = "Reason cannot exceed 500 characters")
    private String reason;
}