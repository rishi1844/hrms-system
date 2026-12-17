package com.hrms_backend.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LeaveBalanceAdjustReq {

    @NotNull(message = "Adjustment days are required")
    private Integer adjustmentDays;

    @NotBlank(message = "Adjustment reason is required")
    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}