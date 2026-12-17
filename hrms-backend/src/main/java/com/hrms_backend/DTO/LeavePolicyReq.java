package com.hrms_backend.DTO;

import com.hrms_backend.Entity.LeaveType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LeavePolicyReq {

    @NotNull(message = "LeaveType is Required!")
    private LeaveType leaveType;

    @NotNull(message = "Leave year is required")
    @Min(value = 2000, message = "Invalid leave year")
    @Max(value = 9999, message = "Invalid leave year")
    private Integer leaveYear;

    @NotNull(message = "Annual allocation is required")
    @Min(value = 0, message = "Allocation cannot be negative")
    private Integer annualAllocation;

    @NotNull(message = "Carry forward status is required")
    private Boolean carryForwardAllowed;

    @NotNull(message = "Maximum carry forward is required")
    @Min(value = 0, message = "Carry forward cannot be negative")
    private Integer maxCarryForward;

}
