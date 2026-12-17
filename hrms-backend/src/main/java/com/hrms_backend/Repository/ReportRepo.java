package com.hrms_backend.Repository;

import com.hrms_backend.DTO.ReportRows.*;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.PayrollStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.LocalDate;

public interface ReportRepo extends Repository<Employee, Long> {

    String EMPLOYEE_COLUMNS = "e.id, e.employeeCode, u.name, d.id, d.name";
    String EMPLOYEE_JOINS = " join e.user u join e.department d ";
    String FILTER_EMPLOYEES = """
            where (:employeeId is null or e.id = :employeeId)
              and (:departmentId is null or d.id = :departmentId)
            """;
    String DEPARTMENT_FILTER = """
            where (:departmentId is null or d.id = :departmentId)
              and (:enabled is null or d.enabled = :enabled)
            """;
    String ATTENDANCE_FILTER = """
            from Attendance a join a.employee e
            """ + EMPLOYEE_JOINS + FILTER_EMPLOYEES + """
              and a.attendanceDate between :fromDate and :toDate
            """;
    String IS_LATE = "(a.lateArrival = true or a.status = LATE)";

    @Query("select new com.hrms_backend.DTO.ReportRows$EmployeeRow(" + EMPLOYEE_COLUMNS + """
            , e.designation, e.joinDate, e.lastWorkingDate, u.enabled)
            from Employee e
            """ + EMPLOYEE_JOINS + FILTER_EMPLOYEES + """
              and (:enabled is null or u.enabled = :enabled)
              and (:fromDate is null or e.joinDate >= :fromDate)
              and (:toDate is null or e.joinDate <= :toDate)
            """)
    Page<EmployeeRow> employees(Long employeeId, Long departmentId, Boolean enabled,
                                LocalDate fromDate, LocalDate toDate, Pageable pageable);

    @Query(value = """
            select new com.hrms_backend.DTO.ReportRows$DepartmentRow(
                d.id, d.name, d.enabled, count(e.id), sum(case when u.enabled = true then 1 else 0 end))
            from Department d left join d.employees e left join e.user u
            """ + DEPARTMENT_FILTER + " group by d.id, d.name, d.enabled",
            countQuery = "select count(d) from Department d " + DEPARTMENT_FILTER)
    Page<DepartmentRow> departments(Long departmentId, Boolean enabled, Pageable pageable);

    @Query("select new com.hrms_backend.DTO.ReportRows$AttendanceRow(a.id, " + EMPLOYEE_COLUMNS + """
            , a.attendanceDate, a.status, a.dayType, a.checkIn, a.checkOut, case when
            """ + IS_LATE + """
            then true else false end, a.lateMinutes, a.workingMinutes)
            """ + ATTENDANCE_FILTER + """
              and (:status is null or a.status = :status)
              and (:lateOnly = false or
            """ + IS_LATE + ")")
    Page<AttendanceRow> attendance(Long employeeId, Long departmentId, LocalDate fromDate, LocalDate toDate,
                                   AttendenceStatus status, boolean lateOnly, Pageable pageable);

    @Query(value = """
            select new com.hrms_backend.DTO.ReportRows$MonthlyAttendanceRow(
            """ + EMPLOYEE_COLUMNS + """
            , year(a.attendanceDate), month(a.attendanceDate), count(a.id),
              sum(case when a.status = PRESENT then 1 else 0 end),
              sum(case when a.status = LATE then 1 else 0 end),
              sum(case when a.status = HALF_DAY then 1 else 0 end),
              sum(case when a.status = ABSENT then 1 else 0 end),
              sum(case when a.status = ON_LEAVE then 1 else 0 end),
              sum(case when a.status = HOLIDAY then 1 else 0 end),
              sum(case when a.status = WEEKLY_OFF then 1 else 0 end),
              sum(case when a.status = IN_PROGRESS then 1 else 0 end),
              sum(case when a.status = MISSING_CHECK_OUT then 1 else 0 end),
              sum(case when
            """ + IS_LATE + """
            then 1 else 0 end), sum(coalesce(a.workingMinutes, 0)))
            """ + ATTENDANCE_FILTER + """
            group by e.id, e.employeeCode, u.name, d.id, d.name, year(a.attendanceDate), month(a.attendanceDate)
            """,
            countQuery = "select count(distinct e.id) " + ATTENDANCE_FILTER)
    Page<MonthlyAttendanceRow> monthlyAttendance(Long employeeId, Long departmentId, LocalDate fromDate,
                                                 LocalDate toDate, Pageable pageable);

    @Query("select new com.hrms_backend.DTO.ReportRows$LeaveBalanceRow(b.id, " + EMPLOYEE_COLUMNS + """
            , b.leaveYear, b.leaveType, b.totalLeaves, b.usedLeaves, b.pendingLeaves)
            from LeaveManage b join b.employee e
            """ + EMPLOYEE_JOINS + FILTER_EMPLOYEES + " and b.leaveYear = :leaveYear")
    Page<LeaveBalanceRow> leaveBalances(Long employeeId, Long departmentId, int leaveYear, Pageable pageable);

    @Query("select new com.hrms_backend.DTO.ReportRows$LeaveHistoryRow(l.id, " + EMPLOYEE_COLUMNS + """
            , l.leaveType, l.status, l.startDate, l.endDate, l.chargeableDays, l.appliedAt)
            from Leave l join l.employee e
            """ + EMPLOYEE_JOINS + FILTER_EMPLOYEES + """
              and l.startDate <= :toDate and l.endDate >= :fromDate
              and (:status is null or l.status = :status)
            """)
    Page<LeaveHistoryRow> leaveHistory(Long employeeId, Long departmentId, LocalDate fromDate, LocalDate toDate,
                                      LeaveStatus status, Pageable pageable);

    @Query("select new com.hrms_backend.DTO.ReportRows$PayrollRow(p.id, " + EMPLOYEE_COLUMNS + """
            , p.periodStart, p.currency, p.baseSalary, p.additionalEarnings, p.deductions, p.grossEarnings,
              p.netPayable, p.status, p.finalizedAt, p.simulatedAt)
            from PayrollRecord p join p.employee e
            """ + EMPLOYEE_JOINS + FILTER_EMPLOYEES + """
              and p.periodStart = :periodStart
              and (:status is null or p.status = :status)
            """)
    Page<PayrollRow> payroll(Long employeeId, Long departmentId, LocalDate periodStart, PayrollStatus status,
                             Pageable pageable);
}
