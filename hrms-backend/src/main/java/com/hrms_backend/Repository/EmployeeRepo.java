package com.hrms_backend.Repository;

import com.hrms_backend.DTO.EmployeeDirectoryRes;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmployeeRepo extends JpaRepository<Employee, Long> {

    boolean existsByEmployeeCode(String employeeCode);

    boolean existsByUser_Id(Long userId);

    Page<Employee> findByDepartment_NameIgnoreCase(
            String department,
            Pageable pageable
    );

    Page<Employee> findByDepartment_Id(
            Long departmentId,
            Pageable pageable
    );

    Page<Employee> findByUser_NameContainingIgnoreCaseOrUser_EmailContainingIgnoreCase(
            String name,
            String email,
            Pageable pageable
    );

    Page<Employee> findByManager_Id(Long managerId, Pageable pageable);

    boolean existsByIdAndManager_Id(Long employeeId, Long managerId);

    long countByManager_IdAndUser_EnabledTrue(Long managerId);

    @Query("""
            select new com.hrms_backend.DTO.EmployeeDirectoryRes(
                e.id, e.employeeCode, u.name, d.id, d.name, e.designation, u.enabled)
            from Employee e join e.user u join e.department d
            where e.manager.id = :managerId
            order by e.id
            """)
    Page<EmployeeDirectoryRes> findManagerDirectory(Long managerId, Pageable pageable);

    @Query("""
            select new com.hrms_backend.DTO.EmployeeDirectoryRes(
                e.id, e.employeeCode, u.name, d.id, d.name, e.designation, u.enabled)
            from Employee e join e.user u join e.department d
            where e.manager.id = :managerId and u.enabled = true and e.joinDate <= :date
              and (e.lastWorkingDate is null or e.lastWorkingDate >= :date)
              and (exists (
                      select a.id from Attendance a
                      where a.employee = e and a.attendanceDate = :date and a.status = :attendanceStatus
                  ) or (:chargeable = true
                      and not exists (
                          select a.id from Attendance a where a.employee = e and a.attendanceDate = :date
                      )
                      and exists (
                          select l.id from Leave l
                          where l.employee = e and l.status = :leaveStatus and :date between l.startDate and l.endDate
                      )
                  ))
            order by e.id
            """)
    Page<EmployeeDirectoryRes> findManagerEmployeesOnLeave(Long managerId, LocalDate date, boolean chargeable,
                                                          AttendenceStatus attendanceStatus, LeaveStatus leaveStatus,
                                                          Pageable pageable);

    Optional<Employee> findByUser_Email(String email);

    @Query("select e.id from Employee e where e.user.email = :email")
    Optional<Long> findIdByUserEmail(String email);

    long countByUser_EnabledTrue();

    @Query("""
            select count(e)
            from Employee e join e.user u
            where u.enabled = true and e.joinDate <= :date
              and (e.lastWorkingDate is null or e.lastWorkingDate >= :date)
              and (:managerId is null or e.manager.id = :managerId)
            """)
    long countAttendanceEligible(LocalDate date, Long managerId);

    interface JoiningCount {
        int getJoinYear();
        int getJoinMonth();
        long getTotal();
    }

    @Query("""
            select year(e.joinDate) as joinYear, month(e.joinDate) as joinMonth, count(e) as total
            from Employee e
            where e.joinDate between :start and :end
            group by year(e.joinDate), month(e.joinDate)
            """)
    List<JoiningCount> countJoinsByMonth(LocalDate start, LocalDate end);

    interface RecentJoiner {
        Long getEmployeeId();
        String getEmployeeCode();
        String getEmployeeName();
        String getDepartmentName();
        String getDesignation();
        LocalDate getJoinDate();
    }

    @Query("""
            select e.id as employeeId, e.employeeCode as employeeCode, u.name as employeeName,
                   d.name as departmentName, e.designation as designation, e.joinDate as joinDate
            from Employee e join e.user u join e.department d
            where e.joinDate between :start and :end
            order by e.joinDate desc, e.id desc
            """)
    List<RecentJoiner> findRecentJoiners(LocalDate start, LocalDate end, Pageable pageable);

    @Query("""
            select e.id as referenceId, e.id as employeeId, u.name as employeeName, e.createdAt as occurredAt
            from Employee e join e.user u
            where e.createdAt <= :asOf
            order by e.createdAt desc, e.id desc
            """)
    List<EmployeeActivityRow> findRecentProfileCreations(LocalDateTime asOf, Pageable pageable);

    @Query("""
            select new com.hrms_backend.DTO.EmployeeDirectoryRes(
                e.id, e.employeeCode, u.name, d.id, d.name, e.designation, u.enabled)
            from Employee e join e.user u join e.department d
            where (:search is null or lower(u.name) like :search escape '!'
                   or lower(e.employeeCode) like :search escape '!')
            and (:departmentId is null or d.id = :departmentId)
            and (:designation is null or lower(e.designation) = :designation)
            and (:enabled is null or u.enabled = :enabled)
            """)
    Page<EmployeeDirectoryRes> searchDirectory(String search, Long departmentId, String designation,
                                                Boolean enabled, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM Employee e WHERE e.id = :id")
    Optional<Employee> findByIdForUpdate(@Param("id") Long id);
}
