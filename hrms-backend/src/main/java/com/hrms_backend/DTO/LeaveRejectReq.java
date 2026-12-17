package com.hrms_backend.DTO;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LeaveRejectReq {

    @NotBlank(message = "Rejection reason is required")
    private String rejectionReason;
}
