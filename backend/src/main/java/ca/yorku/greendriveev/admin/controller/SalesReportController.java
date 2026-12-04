package ca.yorku.greendriveev.admin.controller;

import ca.yorku.greendriveev.admin.dto.SalesReportDTO;
import ca.yorku.greendriveev.admin.service.SalesReportService;
import org.springframework.web.bind.annotation.*;

/** PB26: admin monthly sales report. Access is restricted in SecurityConfig. */
@RestController
@RequestMapping("/api/v1/admin/reports/sales")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class SalesReportController {

    private final SalesReportService reports;

    public SalesReportController(SalesReportService reports) {
        this.reports = reports;
    }

    @GetMapping
    public SalesReportDTO monthly(@RequestParam(name = "year", required = false) Integer year,
                                  @RequestParam(name = "month", required = false) Integer month) {
        return reports.monthlyReport(year, month);
    }
}
