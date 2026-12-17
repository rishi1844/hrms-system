package com.hrms_backend.Repository;

import com.hrms_backend.Entity.Attendance;
import com.hrms_backend.Entity.AttendenceStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttendenceRepo
        extends JpaRepository<Attendance, Long> {

    interface AttendanceStatusCount {
        AttendenceStatus getStatus();
        long getTotal();
    }

    interface DailyAttendanceCount extends AttendanceStatusCount {
        LocalDate getAttendanceDate();
    }

    interface TodayAttendanceCount extends AttendanceStatusCount {
        long getLateArrivals();
        long getOpenCheckIns();
    }

    @Query("""
            select a.attendanceDate as attendanceDate, a.status as status, count(a) as total
            from Attendance a
            where a.attendanceDate between :start and :end
            group by a.attendanceDate, a.status
            """)
    List<DailyAttendanceCount> countStatusesByDate(LocalDate start, LocalDate end);

    @Query("""
            select a.status as status, count(a) as total,
                   sum(case when a.lateArrival = true then 1 else 0 end) as lateArrivals,
                   sum(case when a.checkIn is not null and a.checkOut is null then 1 else 0 end) as openCheckIns
            from Attendance a join a.employee e join e.user u
            where a.attendanceDate = :date and e.joinDate <= :date and u.enabled = true
              and (e.lastWorkingDate is null or e.lastWorkingDate >= :date)
              and (:managerId is null or e.manager.id = :managerId)
            group by a.status
            """)
    List<TodayAttendanceCount> countActiveTodayAttendance(LocalDate date, Long managerId);

    interface TeamAttendanceRow {
        Long getAttendanceId();
        Long getEmployeeId();
        String getEmployeeName();
        LocalDate getAttendanceDate();
        AttendenceStatus getStatus();
        LocalDateTime getCheckIn();
        LocalDateTime getCheckOut();
        Long getWorkingMinutes();
    }

    @Query("""
            select a.id as attendanceId, e.id as employeeId, u.name as employeeName,
                   a.attendanceDate as attendanceDate, a.status as status, a.checkIn as checkIn,
                   a.checkOut as checkOut, a.workingMinutes as workingMinutes
            from Attendance a join a.employee e join e.user u
            where e.manager.id = :managerId and (:employeeId is null or e.id = :employeeId)
              and (:status is null or a.status = :status)
              and a.attendanceDate between :start and :end
            order by a.attendanceDate desc, a.id desc
            """)
    Page<TeamAttendanceRow> findTeamAttendance(Long managerId, Long employeeId, AttendenceStatus status,
                                               LocalDate start, LocalDate end, Pageable pageable);

    @Query("""
            select a.id as referenceId, e.id as employeeId, u.name as employeeName, a.checkIn as occurredAt
            from Attendance a join a.employee e join e.user u
            where a.checkIn <= :asOf
            order by a.checkIn desc, a.id desc
            """)
    List<EmployeeActivityRow> findRecentCheckIns(LocalDateTime asOf, Pageable pageable);

    @Query("""
            select a.id as referenceId, e.id as employeeId, u.name as employeeName, a.checkOut as occurredAt
            from Attendance a join a.employee e join e.user u
            where a.checkOut <= :asOf
            order by a.checkOut desc, a.id desc
            """)
    List<EmployeeActivityRow> findRecentCheckOuts(LocalDateTime asOf, Pageable pageable);

    boolean existsByEmployee_IdAndAttendanceDate(
            Long employeeId,
            LocalDate attendanceDate
    );

    boolean existsByEmployee_IdAndAttendanceDateLessThan(Long employeeId, LocalDate date);

    Optional<Attendance> findByEmployee_IdAndAttendanceDate(
            Long employeeId,
            LocalDate attendanceDate
    );

    Page<Attendance> findByEmployee_Id(
            Long employeeId,
            Pageable pageable
    );

    Page<Attendance> findByAttendanceDate(
            LocalDate attendanceDate,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "leave")
    List<Attendance>
    findByEmployee_IdAndAttendanceDateBetween(
            Long employeeId,
            LocalDate startDate,
            LocalDate endDate
    );

    Page<Attendance> findByAttendanceDateBetween(
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );

    Page<Attendance> findByStatusAndAttendanceDateBetween(
            AttendenceStatus status,
            LocalDate startDate,
            LocalDate endDate,
            Pageable pageable
    );

    boolean existsByEmployee_IdAndAttendanceDateBetween(
            Long employeeId,
            LocalDate startDate,
            LocalDate endDate
    );
}
