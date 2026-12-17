package com.hrms_backend.Service;

import com.hrms_backend.DTO.ReportQuery;
import com.hrms_backend.DTO.ReportRows.Row;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Entity.PayrollStatus;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.ReportRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final int EXPORT_LIMIT = 10_000;
    private static final String EMPLOYEE_COLUMNS = "employeeId,employeeCode,employeeName,departmentId,departmentName";
    private static final String ATTENDANCE_HEADER = "id," + EMPLOYEE_COLUMNS
            + ",date,status,dayType,checkIn,checkOut,lateArrival,lateMinutes,workingMinutes";
    private static final Map<String, String> ATTENDANCE_SORT = Map.of(
            "id", "id", "date", "attendanceDate", "employeeName", "u.name", "workingMinutes", "workingMinutes",
            "lateMinutes", "lateMinutes", "checkIn", "checkIn", "status", "status");

    private final ReportRepo reports;

    public ReportService(ReportRepo reports) {
        this.reports = reports;
    }

    public Page<? extends Row> getReport(String slug, ReportQuery query) {
        Report report = resolveReport(slug);
        int page = query.page() == null ? 0 : query.page();
        int size = query.size() == null ? 20 : query.size();
        if (page < 0 || size < 1 || size > 100 || (long) page * size > Integer.MAX_VALUE) {
            throw new BadRequestException("Use a non-negative page and a size between 1 and 100 within the report range");
        }
        return fetch(report, query, PageRequest.of(page, size, sort(report, query.sort())));
    }

    public byte[] exportCsv(String slug, ReportQuery query) {
        Report report = resolveReport(slug);
        Page<? extends Row> data = fetch(report, query, PageRequest.of(0, EXPORT_LIMIT, sort(report, query.sort())));
        if (data.getTotalElements() > EXPORT_LIMIT) {
            throw new BadRequestException("CSV exports are limited to 10000 rows. Narrow the report filters.");
        }

        StringBuilder csv = new StringBuilder("\uFEFF").append(report.header).append("\r\n");
        for (Row row : data) {
            appendCsvRow(csv, row.csvValues());
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private Page<? extends Row> fetch(Report report, ReportQuery query, Pageable pageable) {
        validateFilters(report, query);
        LocalDate today = LocalDate.now(BUSINESS_ZONE);
        Long employeeId = query.employeeId();
        Long departmentId = query.departmentId();
        LocalDate fromDate = query.from();
        LocalDate toDate = query.to();
        YearMonth period = period(query, today);
        String status = query.status();

        return switch (report) {
            case EMPLOYEES -> reports.employees(employeeId, departmentId, enabled(status), fromDate, toDate, pageable);
            case DEPARTMENTS -> reports.departments(departmentId, enabled(status), pageable);
            case DAILY_ATTENDANCE -> reports.attendance(employeeId, departmentId,
                    fromDate == null ? today : fromDate, toDate == null ? today : toDate,
                    status(status, AttendenceStatus.class), false, pageable);
            case LATE_ARRIVALS, ABSENCES -> reports.attendance(employeeId, departmentId,
                    fromDate == null ? today.withDayOfMonth(1) : fromDate, toDate == null ? today : toDate,
                    report == Report.ABSENCES ? AttendenceStatus.ABSENT : status(status, AttendenceStatus.class),
                    report == Report.LATE_ARRIVALS, pageable);
            case MONTHLY_ATTENDANCE -> reports.monthlyAttendance(employeeId, departmentId,
                    period.atDay(1), period.atEndOfMonth(), pageable);
            case LEAVE_BALANCES -> reports.leaveBalances(employeeId, departmentId,
                    query.year() == null ? today.getYear() : query.year(), pageable);
            case LEAVE_HISTORY -> reports.leaveHistory(employeeId, departmentId,
                    fromDate == null ? period.atDay(1) : fromDate, toDate == null ? period.atEndOfMonth() : toDate,
                    status(status, LeaveStatus.class), pageable);
            case PAYROLL -> reports.payroll(employeeId, departmentId, period.atDay(1),
                    status(status, PayrollStatus.class), pageable);
        };
    }

    private void validateFilters(Report report, ReportQuery query) {
        if ((query.employeeId() != null && query.employeeId() <= 0)
                || (query.departmentId() != null && query.departmentId() <= 0)) {
            throw new BadRequestException("Employee and department IDs must be positive");
        }
        if (report == Report.DEPARTMENTS && query.employeeId() != null) {
            throw new BadRequestException("The departments report accepts departmentId");
        }
        if (query.status() != null && !report.filterByStatus) {
            throw new BadRequestException("Status is unavailable for this report");
        }
        if (query.from() != null || query.to() != null) {
            if (report.periodFilter != PeriodFilter.DATE_RANGE) {
                throw new BadRequestException("Date range is unavailable for this report");
            }
            if (query.from() == null || query.to() == null || query.from().isAfter(query.to())
                    || query.from().getYear() < 1000 || query.to().getYear() > 9999) {
                throw new BadRequestException("Provide both from and to dates in order, within years 1000 to 9999");
            }
        }
        if (query.year() != null && (report.periodFilter != PeriodFilter.MONTH && report.periodFilter != PeriodFilter.YEAR
                || query.year() < 2000 || query.year() > 9999)) {
            throw new BadRequestException("Use a year between 2000 and 9999 on monthly attendance, leave balances or payroll");
        }
        if (query.month() != null && (report.periodFilter != PeriodFilter.MONTH
                || query.year() == null || query.month() < 1 || query.month() > 12)) {
            throw new BadRequestException("Provide year and a month between 1 and 12 on monthly attendance or payroll");
        }
        if (report.periodFilter == PeriodFilter.MONTH && query.year() != null && query.month() == null) {
            throw new BadRequestException("Provide both year and month");
        }
    }

    private YearMonth period(ReportQuery query, LocalDate today) {
        return query.month() == null ? YearMonth.from(today) : YearMonth.of(query.year(), query.month());
    }

    private Boolean enabled(String value) {
        return value == null ? null : status(value, EnabledStatus.class) == EnabledStatus.ENABLED;
    }

    private <T extends Enum<T>> T status(String value, Class<T> type) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid status for this report");
        }
    }

    private Sort sort(Report report, String requested) {
        String[] parts = requested == null ? report.defaultSort.split(",") : requested.split(",", -1);
        String field = report.sortFields.get(parts[0]);
        if (field == null || parts.length > 2) {
            throw new BadRequestException("Sort must use a supported report field and an optional asc or desc direction");
        }
        Sort.Direction direction = parts.length == 1 ? Sort.Direction.ASC : Sort.Direction.fromString(parts[1]);
        Sort order = Sort.by(direction, field);
        return field.equals(report.tieBreaker) ? order : order.and(Sort.by(report.tieBreaker));
    }

    private Report resolveReport(String slug) {
        for (Report report : Report.values()) {
            if (report.slug.equals(slug)) {
                return report;
            }
        }
        throw new ResourceNotFoundException("Report not found");
    }

    private void appendCsvRow(StringBuilder csv, Object[] values) {
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            Object value = values[i];
            if (value instanceof BigDecimal amount) {
                csv.append(amount.toPlainString());
            } else if (value instanceof Number || value instanceof Boolean) {
                csv.append(value);
            } else if (value != null) {
                String cell = value.toString();
                String start = cell.stripLeading();
                csv.append('"');
                if ((!cell.isEmpty() && "\t\r\n".indexOf(cell.charAt(0)) >= 0)
                        || (!start.isEmpty() && "=+-@＝＋－＠".indexOf(start.charAt(0)) >= 0)) {
                    csv.append('\'');
                }
                csv.append(cell.replace("\"", "\"\"")).append('"');
            }
        }
        csv.append("\r\n");
    }

    private enum PeriodFilter { NONE, DATE_RANGE, MONTH, YEAR }

    private enum EnabledStatus { ENABLED, DISABLED }

    private enum Report {
        EMPLOYEES("employees", "id,employeeCode,employeeName,departmentId,departmentName,designation,joinDate,lastWorkingDate,enabled",
                PeriodFilter.DATE_RANGE, true, "employeeName,asc", "id",
                Map.of("id", "id", "employeeName", "u.name", "employeeCode", "employeeCode", "joinDate", "joinDate",
                        "departmentName", "d.name")),
        DEPARTMENTS("departments", "id,name,enabled,totalEmployees,enabledEmployees",
                PeriodFilter.NONE, true, "name,asc", "id", Map.of("id", "id", "name", "name")),
        DAILY_ATTENDANCE("daily-attendance", ATTENDANCE_HEADER,
                PeriodFilter.DATE_RANGE, true, "date,desc", "id", ATTENDANCE_SORT),
        MONTHLY_ATTENDANCE("monthly-attendance", EMPLOYEE_COLUMNS
                + ",year,month,totalRecords,presentDays,lateDays,halfDays,absentDays,leaveDays,holidayDays,weeklyOffDays"
                + ",inProgressDays,missingCheckoutDays,lateArrivals,workingMinutes",
                PeriodFilter.MONTH, false, "employeeName,asc", "e.id",
                Map.of("employeeId", "e.id", "employeeCode", "e.employeeCode", "employeeName", "u.name",
                        "departmentName", "d.name")),
        LATE_ARRIVALS("late-arrivals", ATTENDANCE_HEADER,
                PeriodFilter.DATE_RANGE, true, "date,desc", "id", ATTENDANCE_SORT),
        ABSENCES("absences", ATTENDANCE_HEADER,
                PeriodFilter.DATE_RANGE, false, "date,desc", "id", ATTENDANCE_SORT),
        LEAVE_BALANCES("leave-balances", "id," + EMPLOYEE_COLUMNS
                + ",year,leaveType,totalLeaves,usedLeaves,pendingLeaves,availableLeaves",
                PeriodFilter.YEAR, false, "employeeName,asc", "id",
                Map.of("id", "id", "employeeName", "u.name", "leaveType", "leaveType", "totalLeaves", "totalLeaves")),
        LEAVE_HISTORY("leave-history", "id," + EMPLOYEE_COLUMNS + ",leaveType,status,startDate,endDate,chargeableDays,appliedAt",
                PeriodFilter.DATE_RANGE, true, "startDate,desc", "id",
                Map.of("id", "id", "employeeName", "u.name", "startDate", "startDate", "endDate", "endDate",
                        "status", "status")),
        PAYROLL("payroll", "id," + EMPLOYEE_COLUMNS
                + ",periodStart,currency,baseSalary,additionalEarnings,deductions,grossEarnings,netPayable,status,paymentStatus,finalizedAt,simulatedAt",
                PeriodFilter.MONTH, true, "employeeName,asc", "id",
                Map.of("id", "id", "employeeName", "u.name", "netPayable", "netPayable",
                        "grossEarnings", "grossEarnings", "status", "status"));

        private final String slug;
        private final String header;
        private final PeriodFilter periodFilter;
        private final boolean filterByStatus;
        private final String defaultSort;
        private final String tieBreaker;
        private final Map<String, String> sortFields;

        Report(String slug, String header, PeriodFilter periodFilter, boolean filterByStatus,
               String defaultSort, String tieBreaker, Map<String, String> sortFields) {
            this.slug = slug;
            this.header = header;
            this.periodFilter = periodFilter;
            this.filterByStatus = filterByStatus;
            this.defaultSort = defaultSort;
            this.tieBreaker = tieBreaker;
            this.sortFields = sortFields;
        }
    }
}
