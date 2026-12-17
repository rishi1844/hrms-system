package com.hrms_backend.Controller;

import com.hrms_backend.DTO.HRDashboardRes;
import com.hrms_backend.Service.HRDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.ZoneId;

@RestController
@RequestMapping("/hr/dashboard")
public class HRDashboardController {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");

    private final HRDashboardService dashboardService;

    public HRDashboardController(HRDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping
    public HRDashboardRes dashboard() {
        return dashboardService.getDashboard(LocalDateTime.now(BUSINESS_ZONE));
    }
}
