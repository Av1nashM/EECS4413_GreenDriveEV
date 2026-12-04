package ca.yorku.greendriveev.analytics;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import ca.yorku.greendriveev.identity.service.JwtService;
import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UsageApiTest {

    @Autowired MockMvc mvc;
    @Autowired SiteEventRepository events;
    @Autowired VehicleRepository vehicles;
    @Autowired UserRepository users;
    @Autowired CartRepository carts;
    @Autowired JwtService jwt;

    private User user(Role role) {
        User u = new User();
        u.setName("T");
        u.setEmail(UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        u.setRole(role);
        return users.save(u);
    }

    private Vehicle vehicle() {
        return vehicles.save(new Vehicle("Kia", "EV6", 2022, 45000, 10000, "SUV", "h", null));
    }

    private List<SiteEvent> eventsFor(String path) {
        return events.findAll().stream().filter(e -> e.getPath().equals(path)).toList();
    }

    @Test
    void vehicleViews_areRecordedOnce_withVisitorHash_andNotForMissingVehicles() throws Exception {
        Vehicle v = vehicle();
        String path = "/api/vehicles/" + v.getId();
        String agent = "ua-" + UUID.randomUUID();
        mvc.perform(get(path).header("User-Agent", agent)).andExpect(status().isOk());
        mvc.perform(get(path).header("User-Agent", agent)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/vehicles/987654321").header("User-Agent", agent))
            .andExpect(status().isNotFound());

        List<SiteEvent> found = eventsFor(path);
        assertEquals(1, found.size());
        assertEquals(EventType.VEHICLE_VIEW, found.get(0).getType());
        assertEquals(v.getId(), found.get(0).getVehicleId());
        assertEquals(64, found.get(0).getVisitorKey().length());
        assertTrue(eventsFor("/api/v1/vehicles/987654321").isEmpty());
    }

    @Test
    void simultaneousRepeatViews_areRecordedOnce() throws Exception {
        String path = "/api/vehicles/" + vehicle().getId();
        String agent = "ua-" + UUID.randomUUID();
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                pool.submit(() -> {
                    start.await();
                    return mvc.perform(get(path).header("User-Agent", agent));
                });
            }
            start.countDown();
        }
        assertEquals(1, eventsFor(path).size());
    }

    @Test
    void addToCart_recordsTheUser() throws Exception {
        User u = user(Role.CUSTOMER);
        Cart cart = new Cart();
        cart.setUser(u);
        carts.save(cart);
        mvc.perform(post("/api/cart/items").param("userId", u.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"vehicleId\":" + vehicle().getId() + ",\"quantity\":1}"))
            .andExpect(status().isCreated());

        assertTrue(events.findAll().stream().anyMatch(
                e -> e.getType() == EventType.ADD_TO_CART && u.getId().equals(e.getUserId())));
    }

    @Test
    void report_countsByTypeDayAndVehicle() throws Exception {
        Vehicle v = vehicle();
        LocalDateTime day = LocalDateTime.parse("2003-03-02T10:00:00");
        events.save(new SiteEvent(EventType.VEHICLE_VIEW, "/p", v.getId(), null, "a", day));
        events.save(new SiteEvent(EventType.VEHICLE_VIEW, "/p", v.getId(), null, "b", day));
        events.save(new SiteEvent(EventType.CHECKOUT, "/c", null, null, "a", day.plusDays(1)));
        events.save(new SiteEvent(EventType.CHECKOUT, "/c", null, null, "a", day.plusDays(5)));

        mvc.perform(get("/api/v1/admin/reports/usage?from=2003-03-01&to=2003-03-03")
                .header("Authorization", "Bearer " + jwt.generateToken(user(Role.ADMIN))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totals.VEHICLE_VIEW").value(2))
            .andExpect(jsonPath("$.totals.CHECKOUT").value(1))
            .andExpect(jsonPath("$.totals.LOGIN").value(0))
            .andExpect(jsonPath("$.mostViewed[0].name").value("2022 Kia EV6"))
            .andExpect(jsonPath("$.mostViewed[0].views").value(2))
            .andExpect(jsonPath("$.daily", hasSize(3)))
            .andExpect(jsonPath("$.daily[1].counts.VEHICLE_VIEW").value(2));
    }

    @Test
    void badRange_is400_andAdminIsRequired() throws Exception {
        String admin = "Bearer " + jwt.generateToken(user(Role.ADMIN));
        for (String query : new String[] {"from=2003-03-02&to=2003-03-01", "from=nope", "from=2001-01-01&to=2003-01-01"}) {
            mvc.perform(get("/api/v1/admin/reports/usage?" + query).header("Authorization", admin))
                .andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/admin/reports/usage")).andExpect(status().isUnauthorized());
    }
}
