package com.hrms_backend.Service;

import com.hrms_backend.DTO.PayrollAmountsReq;
import com.hrms_backend.DTO.PayrollReq;
import com.hrms_backend.DTO.PayrollRes;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.PayrollRecord;
import com.hrms_backend.Entity.PayrollStatus;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.PayrollRepo;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

@Service
@Transactional(readOnly = true)
public class PayrollService {

    static final String CURRENCY = "INR";
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final PayrollRepo payrollRepo;
    private final EmployeeRepo employeeRepo;
    private final UserRepository userRepo;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public PayrollService(PayrollRepo payrollRepo, EmployeeRepo employeeRepo, UserRepository userRepo,
                          NotificationService notifications, AuditLogService auditLogs) {
        this.payrollRepo = payrollRepo;
        this.employeeRepo = employeeRepo;
        this.userRepo = userRepo;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    public PayrollRes.Amounts preview(PayrollReq request) {
        Employee employee = employeeRepo.findById(request.employeeId())
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        validateEligibility(employee, period(request.year(), request.month()));
        return calculate(request.amounts());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollRes create(PayrollReq request) {
        YearMonth period = period(request.year(), request.month());
        Employee employee = lockEligibleEmployee(request.employeeId(), period);
        if (payrollRepo.existsByEmployee_IdAndPeriodStart(employee.getId(), period.atDay(1))) {
            throw new ResourceConflictException("Payroll already exists for this employee and month");
        }

        PayrollRecord record = new PayrollRecord(employee, period.atDay(1), CURRENCY, now());
        setAmounts(record, calculate(request.amounts()));
        return toResponse(payrollRepo.save(record));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollRes updateAmounts(Long id, PayrollAmountsReq request) {
        PayrollRecord record = findRecord(id);
        if (record.getStatus() == PayrollStatus.FINALIZED) {
            throw new ResourceConflictException("Finalized payroll amounts cannot be changed");
        }

        lockEligibleEmployee(record.getEmployee().getId(), YearMonth.from(record.getPeriodStart()));
        setAmounts(record, calculate(request));
        record.setStatus(PayrollStatus.CALCULATED);
        record.setApprovedAt(null);
        record.setApprovedBy(null);
        return toResponse(record);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PayrollRes advance(Long id, PayrollStatus target, String actorEmail) {
        PayrollRecord record = findRecord(id);
        if (record.getStatus() == target) {
            return toResponse(record);
        }
        PayrollStatus required = switch (target) {
            case REVIEWED -> PayrollStatus.CALCULATED;
            case APPROVED -> PayrollStatus.REVIEWED;
            case FINALIZED -> PayrollStatus.APPROVED;
            case CALCULATED -> throw new BadRequestException("Update payroll amounts to recalculate");
        };
        if (record.getStatus() != required) {
            throw new ResourceConflictException("Payroll must be " + required + " before moving to " + target);
        }

        lockEligibleEmployee(record.getEmployee().getId(), YearMonth.from(record.getPeriodStart()));
        if (target == PayrollStatus.APPROVED) {
            Long actor = actorId(actorEmail);
            record.setApprovedBy(actor);
            record.setApprovedAt(now());
            auditLogs.record(AuditAction.PAYROLL_APPROVED, id, actor);
        } else if (target == PayrollStatus.FINALIZED) {
            Long actor = actorId(actorEmail);
            record.captureFinalization(actor, now());
            auditLogs.record(AuditAction.PAYROLL_FINALIZED, id, actor);
        }
        record.setStatus(target);
        if (target == PayrollStatus.FINALIZED) {
            notifications.record(record.getEmployee().getUser(), NotificationType.PAYSLIP_AVAILABLE, record.getId());
        }
        return toResponse(record);
    }

    @Transactional
    public PayrollRes simulatePayment(Long id, String actorEmail) {
        PayrollRecord record = findRecord(id);
        if (record.getStatus() != PayrollStatus.FINALIZED) {
            throw new ResourceConflictException("Payroll must be finalized before simulating payment");
        }
        if (record.getSimulatedAt() == null) {
            record.setSimulatedBy(actorId(actorEmail));
            record.setSimulatedAt(now());
        }
        return toResponse(record);
    }

    public PayrollRes get(Long id) {
        return toResponse(findRecord(id));
    }

    public Page<PayrollRes> list(int year, int month, int page, int size) {
        return payrollRepo.findByPeriodStart(period(year, month).atDay(1),
                pageRequest(page, size, Sort.by("id"))).map(this::toResponse);
    }

    public Page<PayrollRes> getMine(String email, int page, int size) {
        Employee employee = employeeRepo.findByUser_Email(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        return payrollRepo.findByEmployee_IdAndStatus(employee.getId(), PayrollStatus.FINALIZED,
                pageRequest(page, size, Sort.by(Sort.Direction.DESC, "periodStart"))).map(this::toResponse);
    }

    private PayrollRes.Amounts calculate(PayrollAmountsReq request) {
        BigDecimal baseSalary = request.baseSalary().setScale(2);
        BigDecimal earnings = normalizeOptionalAmount(request.additionalEarnings());
        BigDecimal deductions = normalizeOptionalAmount(request.deductions());
        BigDecimal gross = baseSalary.add(earnings);
        if (deductions.compareTo(gross) > 0) {
            throw new BadRequestException("Deductions cannot exceed gross earnings");
        }
        return new PayrollRes.Amounts(CURRENCY, baseSalary, earnings, deductions, gross, gross.subtract(deductions));
    }

    private BigDecimal normalizeOptionalAmount(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2);
    }

    private void setAmounts(PayrollRecord record, PayrollRes.Amounts amounts) {
        record.setAmounts(amounts.baseSalary(), amounts.additionalEarnings(), amounts.deductions(),
                amounts.grossEarnings(), amounts.netPayable());
    }

    private PayrollRes toResponse(PayrollRecord record) {
        PayrollRes.Amounts amounts = new PayrollRes.Amounts(record.getCurrency(), record.getBaseSalary(),
                record.getAdditionalEarnings(), record.getDeductions(), record.getGrossEarnings(), record.getNetPayable());
        boolean simulated = record.getSimulatedAt() != null;
        return new PayrollRes(record.getId(), record.getEmployee().getId(), record.getPeriodStart().getYear(),
                record.getPeriodStart().getMonthValue(), amounts, record.getStatus(),
                simulated ? PayrollRes.PaymentStatus.SIMULATED_PAID : PayrollRes.PaymentStatus.UNPAID,
                simulated ? "SIM-PAYROLL-" + record.getId() : null, record.getFinalizedAt(), record.getSimulatedAt());
    }

    private PayrollRecord findRecord(Long id) {
        return payrollRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll record not found"));
    }

    private Employee lockEligibleEmployee(Long employeeId, YearMonth period) {
        Employee employee = employeeRepo.findByIdForUpdate(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        validateEligibility(employee, period);
        return employee;
    }

    private void validateEligibility(Employee employee, YearMonth period) {
        User user = employee.getUser();
        if (user.getApprovalStatus() != ApprovalStatus.APPROVED
                || (!Boolean.TRUE.equals(user.getEnabled()) && employee.getExitedAt() == null)) {
            throw new ResourceConflictException("Payroll requires an approved employee with active or completed employment");
        }
        if (employee.getJoinDate().isAfter(period.atEndOfMonth())) {
            throw new BadRequestException("Payroll month is before the employee joined");
        }
        if (employee.getLastWorkingDate() != null && period.atDay(1).isAfter(employee.getLastWorkingDate())) {
            throw new BadRequestException("Payroll month is after the employee's last working date");
        }
    }

    private Long actorId(String email) {
        return userRepo.findByEmail(email).map(User::getId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll operator not found"));
    }

    private YearMonth period(int year, int month) {
        if (year < 2000 || year > 9999 || month < 1 || month > 12) {
            throw new BadRequestException("Use a year between 2000 and 9999 and a month between 1 and 12");
        }
        return YearMonth.of(year, month);
    }

    private PageRequest pageRequest(int page, int size, Sort sort) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Page must be non-negative and size must be between 1 and 100");
        }
        return PageRequest.of(page, size, sort);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
    }
}
