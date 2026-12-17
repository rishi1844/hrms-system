package com.hrms_backend.DTO;

import com.hrms_backend.Entity.LeaveType;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private String role;
    private Boolean enabled;
    private String approvalStatus;

    @Getter
    @Setter
    public static class LeaveAdjustmentHistoryRes {

        private Long id;

        private Long leaveBalanceId;

        private Long employeeId;

        private LeaveType leaveType;

        private Integer leaveYear;

        private Integer previousTotalLeaves;

        private Integer adjustmentDays;

        private Integer newTotalLeaves;

        private String reason;

        private Long adjustedById;

        private String adjustedByEmail;

        private LocalDateTime createdDate;
    }
}
