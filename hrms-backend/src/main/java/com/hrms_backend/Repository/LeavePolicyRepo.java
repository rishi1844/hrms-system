package com.hrms_backend.Repository;

import com.hrms_backend.Entity.LeavePolicy;
import com.hrms_backend.Entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeavePolicyRepo extends JpaRepository<LeavePolicy, Long> {

    boolean existsByLeaveTypeAndLeaveYear(
            LeaveType leaveType,
            Integer leaveYear
    );

    boolean existsByLeaveTypeAndLeaveYearAndIdNot(
            LeaveType leaveType,
            Integer leaveYear,
            Long id
    );

    Optional<LeavePolicy> findByLeaveTypeAndLeaveYear(
            LeaveType leaveType,
            Integer leaveYear
    );

    List<LeavePolicy> findByLeaveYear(Integer leaveYear);
}