package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.RegularizationStatus;
import com.hrms_backend.Entity.RegularizationType;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
public class AttendanceRegularizationRes {

    private Long id;

    private Long employeeId;

    private String employeeName;

    private Long attendanceId;

    private LocalDate attendanceDate;

    private RegularizationType regularizationType;

    private LocalDateTime originalCheckIn;

    private LocalDateTime originalCheckOut;

    private AttendenceStatus originalStatus;

    private LocalDateTime reqCheckIn;

    private LocalDateTime reqCheckOut;

    private String reason;

    private RegularizationStatus regularizationStatus;

    private Long reviewedById;

    private String reviewedByName;

    private LocalDateTime reviewedAt;

    private String rejectionReason;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}