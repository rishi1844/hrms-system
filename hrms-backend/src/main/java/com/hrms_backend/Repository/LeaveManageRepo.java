package com.hrms_backend.Repository;

import com.hrms_backend.Entity.LeaveManage;
import com.hrms_backend.Entity.LeaveType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveManageRepo extends JpaRepository<LeaveManage, Long> {

    boolean existsByEmployee_IdAndLeaveTypeAndLeaveYear(
            Long employeeId,
            LeaveType leaveType,
            Integer leaveYear
    );

    Optional<LeaveManage> findByEmployee_IdAndLeaveTypeAndLeaveYear(
            Long employeeId,
            LeaveType leaveType,
            Integer leaveYear
    );

    List<LeaveManage> findByEmployee_IdAndLeaveYear(
            Long employeeId,
            Integer leaveYear
    );

    Page<LeaveManage> findByLeaveYear(
            Integer leaveYear,
            Pageable pageable
    );

    Page<LeaveManage> findByLeaveTypeAndLeaveYear(
            LeaveType leaveType,
            Integer leaveYear,
            Pageable pageable
    );
}