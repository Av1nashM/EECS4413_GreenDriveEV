package ca.yorku.greendriveev.admin.service;

import ca.yorku.greendriveev.admin.dto.SalesReportDTO;

public interface SalesReportService {
    /** year and month may both be null, meaning the current month. */
    SalesReportDTO monthlyReport(Integer year, Integer month);
}
