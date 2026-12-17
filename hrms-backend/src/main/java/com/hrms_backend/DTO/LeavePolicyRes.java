package com.hrms_backend.DTO;

import com.hrms_backend.Entity.LeaveType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class LeavePolicyRes {

    private Long id;

    private LeaveType leaveType;

    private Integer leaveYear;

    private Integer annualAllocation;

    private Boolean carryForwardAllowed;

    private Integer maxCarryForward;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}