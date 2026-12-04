package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.admin.repository.SalesReportRepository;
import ca.yorku.greendriveev.analytics.dto.DashboardDTO;
import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final int ACTIVE_MINUTES = 15;
    private static final int FUNNEL_DAYS = 7;
    private static final int RECENT_EVENTS = 10;

    private final SiteEventRepository events;
    private final VehicleRepository vehicles;
    private final SalesReportRepository sales;

    public DashboardServiceImpl(SiteEventRepository events, VehicleRepository vehicles,
                                SalesReportRepository sales) {
        this.events = events;
        this.vehicles = vehicles;
        this.sales = sales;
    }

    @Override
    @Transactional(readOnly = true)
    public DashboardDTO snapshot() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime end = now.plusSeconds(1);
        LocalDateTime weekAgo = now.minusDays(7);
        LocalDateTime twoWeeksAgo = now.minusDays(14);

        List<SiteEvent> fortnight = events.findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(twoWeeksAgo, end);
        Map<Long, Vehicle> inventory = vehicles.findAll().stream()
                .collect(Collectors.toMap(Vehicle::getId, Function.identity()));

        return new DashboardDTO(
                now,
                activity(since(fortnight, now.minusMinutes(ACTIVE_MINUTES)), inventory),
                batteryHealth(inventory.values(), now.getYear()),
                demand(fortnight, inventory, twoWeeksAgo, weekAgo, end),
                funnel(since(fortnight, now.minusDays(FUNNEL_DAYS))));
    }

    private static List<SiteEvent> since(List<SiteEvent> found, LocalDateTime from) {
        return found.stream().filter(e -> !e.getCreatedAt().isBefore(from)).toList();
    }

    private static long count(List<SiteEvent> found, EventType type) {
        return found.stream().filter(e -> e.getType() == type).count();
    }

    private static Set<String> visitors(List<SiteEvent> found, EventType type) {
        return found.stream().filter(e -> e.getType() == type)
                .map(SiteEvent::getVisitorKey).collect(Collectors.toSet());
    }

    private static DashboardDTO.Activity activity(List<SiteEvent> found, Map<Long, Vehicle> inventory) {
        List<DashboardDTO.RecentEvent> recent = found.stream()
                .sorted(Comparator.comparing(SiteEvent::getCreatedAt).reversed())
                .limit(RECENT_EVENTS)
                .map(e -> {
                    Vehicle v = e.getVehicleId() == null ? null : inventory.get(e.getVehicleId());
                    return new DashboardDTO.RecentEvent(
                            e.getType(), v == null ? null : VehicleNames.name(v), e.getCreatedAt());
                })
                .toList();

        return new DashboardDTO.Activity(
                ACTIVE_MINUTES,
                found.stream().map(SiteEvent::getVisitorKey).distinct().count(),
                count(found, EventType.VEHICLE_VIEW),
                count(found, EventType.CATALOGUE_VISIT),
                count(found, EventType.ADD_TO_CART),
                count(found, EventType.CHECKOUT),
                recent);
    }

    private static DashboardDTO.BatteryHealth batteryHealth(Collection<Vehicle> inventory, int thisYear) {
        List<DashboardDTO.BatteryRow> rows = inventory.stream()
                .filter(v -> v.getMileage() > 0)
                .map(v -> {
                    int age = Math.max(0, thisYear - v.getYear());
                    return new DashboardDTO.BatteryRow(v.getId(), VehicleNames.name(v), v.getMileage(), age,
                            v.getAccidentStatus().name(), BatteryHealthEstimator.estimate(age, v.getMileage()));
                })
                .sorted(Comparator.comparingDouble(DashboardDTO.BatteryRow::estimatedHealth)
                        .thenComparing(DashboardDTO.BatteryRow::vehicleId))
                .toList();

        OptionalDouble average = rows.stream().mapToDouble(DashboardDTO.BatteryRow::estimatedHealth).average();
        return new DashboardDTO.BatteryHealth(
                BatteryHealthEstimator.METHOD,
                rows.size(),
                average.isPresent() ? Math.round(average.getAsDouble() * 10) / 10.0 : null,
                rows.stream().filter(r -> r.estimatedHealth() >= 90).count(),
                rows.stream().filter(r -> r.estimatedHealth() >= 80 && r.estimatedHealth() < 90).count(),
                rows.stream().filter(r -> r.estimatedHealth() < 80).count(),
                rows);
    }

    private static String modelName(Vehicle v) {
        return v.getMake() + " " + v.getModel();
    }

    private DashboardDTO.Demand demand(List<SiteEvent> fortnight, Map<Long, Vehicle> inventory,
                                       LocalDateTime twoWeeksAgo, LocalDateTime weekAgo, LocalDateTime end) {
        // per model: views last 7, views previous 7, sold last 7, sold previous 7
        Map<String, long[]> byModel = new TreeMap<>();
        for (SiteEvent e : fortnight) {
            Vehicle v = e.getType() == EventType.VEHICLE_VIEW ? inventory.get(e.getVehicleId()) : null;
            if (v != null) {
                byModel.computeIfAbsent(modelName(v), k -> new long[4])[e.getCreatedAt().isBefore(weekAgo) ? 1 : 0]++;
            }
        }
        addSales(byModel, inventory, weekAgo, end, 2);
        addSales(byModel, inventory, twoWeeksAgo, weekAgo, 3);

        List<DashboardDTO.DemandRow> rows = byModel.entrySet().stream()
                .map(entry -> {
                    long[] n = entry.getValue();
                    long last = DemandTrend.score(n[0], n[2]);
                    long previous = DemandTrend.score(n[1], n[3]);
                    return new DashboardDTO.DemandRow(entry.getKey(), n[0], n[1], n[2], n[3],
                            DemandTrend.projected(last, previous), DemandTrend.trend(last, previous));
                })
                .sorted(Comparator.comparingDouble(DashboardDTO.DemandRow::projectedScore).reversed())
                .toList();

        return new DashboardDTO.Demand(DemandTrend.METHOD, rows);
    }

    private void addSales(Map<String, long[]> byModel, Map<Long, Vehicle> inventory,
                          LocalDateTime from, LocalDateTime to, int slot) {
        for (var sale : sales.salesByVehicle(from, to)) {
            Vehicle v = inventory.get(sale.getVehicleId());
            if (v != null) {
                byModel.computeIfAbsent(modelName(v), k -> new long[4])[slot] += sale.getQuantity();
            }
        }
    }

    /** Each stage keeps only visitors who also reached the one before, so it can never exceed 100%. */
    static DashboardDTO.Funnel funnel(List<SiteEvent> found) {
        Set<String> viewed = visitors(found, EventType.VEHICLE_VIEW);
        Set<String> carted = visitors(found, EventType.ADD_TO_CART);
        carted.retainAll(viewed);
        Set<String> paid = visitors(found, EventType.CHECKOUT);
        paid.retainAll(carted);

        return new DashboardDTO.Funnel(FUNNEL_DAYS, List.of(
                stage("Viewed a vehicle", count(found, EventType.VEHICLE_VIEW), viewed.size(), viewed.size()),
                stage("Added to cart", count(found, EventType.ADD_TO_CART), carted.size(), viewed.size()),
                stage("Checked out", count(found, EventType.CHECKOUT), paid.size(), viewed.size())));
    }

    private static DashboardDTO.Stage stage(String name, long events, long visitors, long viewers) {
        double percent = viewers == 0 ? 0 : Math.round(1000.0 * visitors / viewers) / 10.0;
        return new DashboardDTO.Stage(name, events, visitors, percent);
    }
}
