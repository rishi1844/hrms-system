package com.hrms_backend.Repository;

import com.hrms_backend.Entity.LeaveAdjustmentHistory;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeaveAdjustmentHistoryRepo
        extends JpaRepository<LeaveAdjustmentHistory, Long> {

    Page<LeaveAdjustmentHistory> findByLeaveManage_Id(
            Long leaveBalanceId,
            Pageable pageable
    );

    Page<LeaveAdjustmentHistory> findByLeaveManage_Employee_Id(
            Long employeeId,
            Pageable pageable
    );

    Page<LeaveAdjustmentHistory> findByLeaveManage_LeaveYear(
            Integer leaveYear,
            Pageable pageable
    );

    Page<LeaveAdjustmentHistory> findByAdjustedBy_Id(
            Long userId,
            Pageable pageable
    );
}