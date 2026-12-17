package com.hrms_backend.Controller;

import com.hrms_backend.DTO.EmployeeDashboardRes;
import com.hrms_backend.Service.EmployeeDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneId;

@RestController
@RequestMapping("/employees/me/dashboard")
public class EmployeeDashboardController {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final EmployeeDashboardService dashboardService;

    public EmployeeDashboardController(EmployeeDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public EmployeeDashboardRes getDashboard(Principal principal) {
        return dashboardService.getMyDashboard(principal.getName(), LocalDate.now(BUSINESS_ZONE),
                EmployeeProfileController.PHOTO_URL);
    }
}
