package ca.yorku.greendriveev.analytics.tracking;

import ca.yorku.greendriveev.analytics.entity.EventType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EventClassificationTest {

    private static EventType type(String method, String path) {
        return EventTrackingFilter.classify(method, path).map(EventTrackingFilter.Tracked::type).orElse(null);
    }

    @Test
    void recognisesTrackedRequests_andIgnoresOthers() {
        assertEquals(EventType.VEHICLE_VIEW, type("GET", "/api/vehicles/7"));
        assertEquals(EventType.VEHICLE_VIEW, type("GET", "/api/v1/vehicles/7"));
        assertEquals(EventType.CATALOGUE_VISIT, type("GET", "/api/v1/vehicles"));
        assertEquals(EventType.ADD_TO_CART, type("POST", "/api/cart/items"));
        assertEquals(EventType.CHECKOUT, type("POST", "/api/checkout"));
        assertEquals(EventType.LOGIN, type("POST", "/api/v1/auth/login"));
        assertEquals(EventType.REGISTRATION, type("POST", "/api/auth/register"));
        assertEquals(EventType.REGISTRATION, type("POST", "/api/accounts"));
        assertNull(type("GET", "/api/vehicles"));
        assertNull(type("OPTIONS", "/api/checkout"));
        assertNull(type("GET", "/api/vehicles/7/reviews"));
        assertNull(type("GET", "/api/v1/admin/reports/usage"));
    }
}
