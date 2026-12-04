package ca.yorku.greendriveev.analytics.controller;

import ca.yorku.greendriveev.analytics.dto.DashboardDTO;
import ca.yorku.greendriveev.analytics.service.DashboardService;
import org.springframework.web.bind.annotation.*;

/** PB28: admin real-time dashboard. Access is restricted in SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/dashboard")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class DashboardController {

    private final DashboardService dashboard;

    public DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping
    public DashboardDTO snapshot() {
        return dashboard.snapshot();
    }
}
