package ca.yorku.greendriveev.analytics.controller;

import ca.yorku.greendriveev.analytics.dto.UsageReportDTO;
import ca.yorku.greendriveev.analytics.service.UsageReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

/** PB27: admin website usage report. Access is restricted in SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/reports/usage")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class UsageReportController {

    private final UsageReportService reports;

    public UsageReportController(UsageReportService reports) {
        this.reports = reports;
    }

    @GetMapping
    public UsageReportDTO usage(
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reports.report(from, to);
    }
}
