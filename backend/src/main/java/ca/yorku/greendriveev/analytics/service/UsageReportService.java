package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.analytics.dto.UsageReportDTO;

import java.time.LocalDate;

public interface UsageReportService {
    /** Either date may be null: the default is the 30 days ending today. */
    UsageReportDTO report(LocalDate from, LocalDate to);
}
