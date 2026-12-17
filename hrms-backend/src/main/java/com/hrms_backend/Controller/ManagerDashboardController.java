package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeDirectoryRes;
import com.hrms_backend.DTO.ManagerDashboardRes;
import com.hrms_backend.DTO.ManagerDashboardRes.AttendanceRecord;
import com.hrms_backend.DTO.ManagerDashboardRes.LeaveRecord;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.LeaveStatus;
import com.hrms_backend.Service.ManagerDashboardService;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneId;

@RestController
@RequestMapping("/manager")
public class ManagerDashboardController {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final ManagerDashboardService dashboardService;

    public ManagerDashboardController(ManagerDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/dashboard")
    public ManagerDashboardRes dashboard(Principal principal) {
        return dashboardService.getDashboard(principal.getName(), LocalDate.now(BUSINESS_ZONE));
    }

    @GetMapping("/team")
    public PagedModel<EmployeeDirectoryRes> team(Principal principal,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(dashboardService.getTeam(principal.getName(), page, size));
    }

    @GetMapping("/team/attendance")
    public PagedModel<AttendanceRecord> attendance(
            Principal principal, @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) AttendenceStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(dashboardService.getAttendance(principal.getName(), LocalDate.now(BUSINESS_ZONE),
                employeeId, status, from, to, page, size));
    }

    @GetMapping("/team/leaves")
    public PagedModel<LeaveRecord> leaveHistory(
            Principal principal, @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(dashboardService.getLeaveHistory(principal.getName(), LocalDate.now(BUSINESS_ZONE),
                employeeId, status, from, to, page, size));
    }

    @GetMapping("/team/leaves/today")
    public PagedModel<EmployeeDirectoryRes> employeesOnLeave(Principal principal,
                                                            @RequestParam(defaultValue = "0") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(dashboardService.getEmployeesOnLeave(principal.getName(), LocalDate.now(BUSINESS_ZONE),
                page, size));
    }

    @GetMapping("/team/leaves/upcoming")
    public PagedModel<LeaveRecord> upcomingLeaves(Principal principal, @RequestParam(required = false) Long employeeId,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(dashboardService.getUpcomingLeaves(principal.getName(), LocalDate.now(BUSINESS_ZONE),
                employeeId, page, size));
    }
}
