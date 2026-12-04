package ca.yorku.greendriveev.analytics.dto;

import ca.yorku.greendriveev.analytics.entity.EventType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Both dates are inclusive. */
public record UsageReportDTO(
        LocalDate from,
        LocalDate to,
        Map<EventType, Long> totals,
        List<VehicleViews> mostViewed,
        List<Day> daily) {

    public record VehicleViews(Long vehicleId, String name, long views) {}

    public record Day(LocalDate date, Map<EventType, Long> counts) {}
}
