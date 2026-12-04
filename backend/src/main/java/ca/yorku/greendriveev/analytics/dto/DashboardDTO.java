package ca.yorku.greendriveev.analytics.dto;

import ca.yorku.greendriveev.analytics.entity.EventType;

import java.time.LocalDateTime;
import java.util.List;

/** PB28: everything the real-time dashboard shows, in one response so it can be polled. */
public record DashboardDTO(
        LocalDateTime generatedAt,
        Activity activity,
        BatteryHealth batteryHealth,
        Demand demand,
        Funnel funnel) {

    public record Activity(int windowMinutes, long activeVisitors, long vehicleViews, long catalogueVisits,
                           long addToCart, long checkouts, List<RecentEvent> recent) {}

    public record RecentEvent(EventType type, String vehicle, LocalDateTime at) {}

    /** Estimates only: the inventory holds no battery measurements. */
    public record BatteryHealth(String method, int vehicleCount, Double averageEstimate,
                                long good, long fair, long watch, List<BatteryRow> vehicles) {}

    public record BatteryRow(Long vehicleId, String name, int mileage, int ageYears,
                             String accidentStatus, double estimatedHealth) {}

    public record Demand(String method, List<DemandRow> models) {}

    public record DemandRow(String model, long viewsLast7, long viewsPrevious7, long soldLast7,
                            long soldPrevious7, double projectedScore, String trend) {}

    public record Funnel(int windowDays, List<Stage> stages) {}

    /** percentOfViewers is the share of the first stage's visitors who got this far. */
    public record Stage(String name, long events, long visitors, double percentOfViewers) {}
}
