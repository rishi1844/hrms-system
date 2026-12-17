package com.hrms_backend.DTO;

import com.hrms_backend.Entity.LeaveType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class LeaveManageRes {

    private Long id;

    private Long employeeId;

    private LeaveType leaveType;

    private Integer leaveYear;

    private Integer totalLeaves;

    private Integer usedLeaves;

    private Integer pendingLeaves;

    private Integer remainingLeaves;

    private Integer availableLeaves;

    private LocalDateTime createdDate;

    private LocalDateTime updatedDate;
}