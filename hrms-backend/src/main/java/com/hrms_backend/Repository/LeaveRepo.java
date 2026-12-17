package com.hrms_backend.Repository;

import com.hrms_backend.Entity.Leave;
import com.hrms_backend.Entity.LeaveStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LeaveRepo extends JpaRepository<Leave, Long> {

    interface LeaveStatusCount {
        LeaveStatus getStatus();
        long getTotal();
    }

    @Query("select l.status as status, count(l) as total from Leave l group by l.status")
    List<LeaveStatusCount> countByStatus();

    @Query("""
            select count(distinct e.id)
            from Leave l join l.employee e join e.user u
            where l.status = :status and :date between l.startDate and l.endDate
              and e.joinDate <= :date and u.enabled = true
              and (e.lastWorkingDate is null or e.lastWorkingDate >= :date)
              and (:managerId is null or e.manager.id = :managerId)
              and not exists (
                  select a.id from Attendance a where a.employee = e and a.attendanceDate = :date
              )
            """)
    long countActiveEmployeesOnLeaveWithoutAttendance(LeaveStatus status, LocalDate date, Long managerId);

    interface TeamLeaveRow {
        Long getLeaveId();
        Long getEmployeeId();
        String getEmployeeName();
        LocalDate getStartDate();
        LocalDate getEndDate();
        LeaveStatus getStatus();
    }

    @Query("""
            select l.id as leaveId, e.id as employeeId, u.name as employeeName,
                   l.startDate as startDate, l.endDate as endDate, l.status as status
            from Leave l join l.employee e join e.user u
            where e.manager.id = :managerId and (:employeeId is null or e.id = :employeeId)
              and (:status is null or l.status = :status)
              and l.startDate <= :end and l.endDate >= :start
            order by l.startDate desc, l.id desc
            """)
    Page<TeamLeaveRow> findTeamLeaveHistory(Long managerId, Long employeeId, LeaveStatus status,
                                           LocalDate start, LocalDate end, Pageable pageable);

    @Query("""
            select l.id as leaveId, e.id as employeeId, u.name as employeeName,
                   l.startDate as startDate, l.endDate as endDate, l.status as status
            from Leave l join l.employee e join e.user u
            where e.manager.id = :managerId and (:employeeId is null or e.id = :employeeId)
              and u.enabled = true and e.joinDate <= l.startDate
              and (e.lastWorkingDate is null or e.lastWorkingDate >= l.endDate)
              and l.status = :status and l.startDate between :start and :end
            order by l.startDate, l.id
            """)
    Page<TeamLeaveRow> findUpcomingTeamLeaves(Long managerId, Long employeeId, LeaveStatus status,
                                             LocalDate start, LocalDate end, Pageable pageable);

    List<Leave> findTop5ByEmployee_IdOrderByAppliedAtDescIdDesc(Long employeeId);

    boolean existsByEmployee_IdAndStartDateLessThan(Long employeeId, LocalDate date);

    Page<Leave> findByEmployee_Id(
            Long employeeId,
            Pageable pageable
    );

    Page<Leave> findByStatus(
            LeaveStatus status,
            Pageable pageable
    );

    Page<Leave> findByEmployee_IdAndStatus(
            Long employeeId,
            LeaveStatus status,
            Pageable pageable
    );

    Page<Leave> findByStartDateLessThanEqualAndEndDateGreaterThanEqual(
            LocalDate toDate,
            LocalDate fromDate,
            Pageable pageable
    );

    // Check overlapping leave applications

    boolean existsByEmployee_IdAndStatusInAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            Long employeeId,
            Collection<LeaveStatus> statuses,
            LocalDate endDate,
            LocalDate startDate
    );

    @Query("""
        SELECT l FROM Leave l
        WHERE l.employee.id = :employeeId
        AND l.status = :status
        AND l.startDate <= :date
        AND l.endDate >= :date
        """)
    Optional<Leave> findEmployeeLeaveForDate(
            @Param("employeeId") Long employeeId,
            @Param("status") LeaveStatus status,
            @Param("date") LocalDate date
    );
}
