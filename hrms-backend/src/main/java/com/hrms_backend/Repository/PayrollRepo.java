package com.hrms_backend.Repository;

import com.hrms_backend.Entity.PayrollRecord;
import com.hrms_backend.Entity.PayrollStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PayrollRepo extends JpaRepository<PayrollRecord, Long> {

    interface MonthlyPayrollCount {
        PayrollStatus getStatus();
        long getTotal();
        long getSimulatedCount();
        BigDecimal getGrossEarnings();
        BigDecimal getNetPayable();
    }

    @Query("""
            select p.status as status, count(p) as total, count(p.simulatedAt) as simulatedCount,
                   sum(p.grossEarnings) as grossEarnings, sum(p.netPayable) as netPayable
            from PayrollRecord p
            where p.periodStart = :periodStart
            group by p.status
            """)
    List<MonthlyPayrollCount> summarizeMonth(LocalDate periodStart);

    boolean existsByEmployee_IdAndPeriodStart(Long employeeId, LocalDate periodStart);

    boolean existsByEmployee_IdAndPeriodStartLessThan(Long employeeId, LocalDate periodStart);

    Page<PayrollRecord> findByPeriodStart(LocalDate periodStart, Pageable pageable);

    Page<PayrollRecord> findByEmployee_IdAndStatus(Long employeeId, PayrollStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"employee", "employee.user", "employee.department"})
    Optional<PayrollRecord> findByIdAndEmployee_IdAndStatus(Long id, Long employeeId, PayrollStatus status);

    @EntityGraph(attributePaths = {"employee", "employee.user", "employee.department"})
    Optional<PayrollRecord> findByIdAndStatus(Long id, PayrollStatus status);
}
