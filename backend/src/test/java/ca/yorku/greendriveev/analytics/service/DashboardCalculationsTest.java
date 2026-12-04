package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DashboardCalculationsTest {

    private static SiteEvent event(EventType type, String visitor) {
        return new SiteEvent(type, "/p", null, null, visitor, LocalDateTime.now());
    }

    @Test
    void batteryEstimate_followsTheFormula_andIsClamped() {
        assertEquals(86.5, BatteryHealthEstimator.estimate(5, 80_000));
        assertEquals(100.0, BatteryHealthEstimator.estimate(0, 0));
        assertEquals(50.0, BatteryHealthEstimator.estimate(30, 900_000));
    }

    @Test
    void demandTrend_comparesTheTwoWeeks() {
        assertEquals(13, DemandTrend.score(3, 2));
        assertEquals("RISING", DemandTrend.trend(12, 10));
        assertEquals("FLAT", DemandTrend.trend(11, 10));
        assertEquals("FALLING", DemandTrend.trend(8, 10));
        assertEquals("RISING", DemandTrend.trend(1, 0));
        assertEquals("FLAT", DemandTrend.trend(0, 0));
        assertEquals(11.0, DemandTrend.projected(12, 10));
    }

    @Test
    void funnel_onlyCountsVisitorsWhoReachedThePreviousStage() {
        var stages = DashboardServiceImpl.funnel(List.of(
                event(EventType.VEHICLE_VIEW, "a"), event(EventType.VEHICLE_VIEW, "a"),
                event(EventType.VEHICLE_VIEW, "b"),
                event(EventType.ADD_TO_CART, "a"), event(EventType.ADD_TO_CART, "never-viewed"),
                event(EventType.CHECKOUT, "a"), event(EventType.CHECKOUT, "b"))).stages();

        assertEquals(3, stages.get(0).events());
        assertEquals(2, stages.get(0).visitors());
        assertEquals(1, stages.get(1).visitors());
        assertEquals(50.0, stages.get(1).percentOfViewers());
        assertEquals(1, stages.get(2).visitors());
    }
}
