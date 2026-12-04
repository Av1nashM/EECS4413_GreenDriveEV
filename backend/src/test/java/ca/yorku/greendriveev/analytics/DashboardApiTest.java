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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardApiTest {

    @Autowired MockMvc mvc;
    @Autowired SiteEventRepository events;
    @Autowired VehicleRepository vehicles;
    @Autowired UserRepository users;
    @Autowired JwtService jwt;

    private String token(Role role) {
        User u = new User();
        u.setName("T");
        u.setEmail(UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        u.setRole(role);
        return "Bearer " + jwt.generateToken(users.save(u));
    }

    @Test
    void snapshot_containsAllFourPanels() throws Exception {
        Vehicle v = vehicles.save(new Vehicle("Polestar", "2", 2021, 41000, 52000, "Sedan", "h", null));
        events.save(new SiteEvent(EventType.VEHICLE_VIEW, "/p", v.getId(), null,
                UUID.randomUUID().toString(), LocalDateTime.now()));

        mvc.perform(get("/api/v1/admin/dashboard").header("Authorization", token(Role.ADMIN)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.activity.windowMinutes").value(15))
            .andExpect(jsonPath("$.activity.activeVisitors").value(greaterThanOrEqualTo(1)))
            .andExpect(jsonPath("$.batteryHealth.method").value(containsString("Estimated")))
            .andExpect(jsonPath("$.batteryHealth.vehicles[*].name").value(hasItem("2021 Polestar 2")))
            .andExpect(jsonPath("$.demand.models[*].model").value(hasItem("Polestar 2")))
            .andExpect(jsonPath("$.funnel.stages", hasSize(3)));
    }

    @Test
    void dashboard_requiresAdmin() throws Exception {
        mvc.perform(get("/api/v1/admin/dashboard")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/dashboard").header("Authorization", token(Role.CUSTOMER)))
            .andExpect(status().isForbidden());
    }
}
