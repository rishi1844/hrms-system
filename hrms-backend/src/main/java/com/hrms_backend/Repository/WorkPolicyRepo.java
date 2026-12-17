package com.hrms_backend.Repository;

import com.hrms_backend.Entity.WorkPolicy;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WorkPolicyRepo extends JpaRepository<WorkPolicy, Long> {

    boolean existsByLeaveYear(Integer leaveYear);

    boolean existsByLeaveYearAndIdNot(
            Integer leaveYear,
            Long id
    );

    Optional<WorkPolicy> findByLeaveYear(Integer leaveYear);

    @EntityGraph(attributePaths = "weeklyOffDays")
    List<WorkPolicy> findByLeaveYearBetween(Integer firstYear, Integer lastYear);
}
