package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.admin.exception.InvalidReportRequestException;
import ca.yorku.greendriveev.analytics.dto.UsageReportDTO;
import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UsageReportServiceImpl implements UsageReportService {

    private static final int MAX_DAYS = 366;
    private static final int TOP_VEHICLES = 10;

    private final SiteEventRepository events;
    private final VehicleNames vehicleNames;

    public UsageReportServiceImpl(SiteEventRepository events, VehicleNames vehicleNames) {
        this.events = events;
        this.vehicleNames = vehicleNames;
    }

    @Override
    @Transactional(readOnly = true)
    public UsageReportDTO report(LocalDate from, LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(29);
        if (start.isAfter(end) || ChronoUnit.DAYS.between(start, end) >= MAX_DAYS
                || start.getYear() < 2000 || end.getYear() > 2100) {
            throw new InvalidReportRequestException(
                    "'from' must not be after 'to', and the range can cover at most " + MAX_DAYS + " days.");
        }

        List<SiteEvent> found = events.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                start.atStartOfDay(), end.plusDays(1).atStartOfDay());

        Map<LocalDate, List<SiteEvent>> byDay = found.stream()
                .collect(Collectors.groupingBy(e -> e.getCreatedAt().toLocalDate()));
        List<UsageReportDTO.Day> daily = start.datesUntil(end.plusDays(1))
                .map(date -> new UsageReportDTO.Day(date, countByType(byDay.getOrDefault(date, List.of()))))
                .toList();

        return new UsageReportDTO(start, end, countByType(found), mostViewed(found), daily);
    }

    private static Map<EventType, Long> countByType(List<SiteEvent> found) {
        Map<EventType, Long> counts = new EnumMap<>(EventType.class);
        for (EventType type : EventType.values()) {
            counts.put(type, 0L);
        }
        found.forEach(e -> counts.merge(e.getType(), 1L, Long::sum));
        return counts;
    }

    private List<UsageReportDTO.VehicleViews> mostViewed(List<SiteEvent> found) {
        Map<Long, Long> views = found.stream()
                .filter(e -> e.getType() == EventType.VEHICLE_VIEW && e.getVehicleId() != null)
                .map(SiteEvent::getVehicleId)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        Map<Long, String> names = vehicleNames.forIds(views.keySet());
        return views.entrySet().stream()
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .limit(TOP_VEHICLES)
                .map(e -> new UsageReportDTO.VehicleViews(e.getKey(),
                        names.getOrDefault(e.getKey(), "Vehicle #" + e.getKey()), e.getValue()))
                .toList();
    }
}
