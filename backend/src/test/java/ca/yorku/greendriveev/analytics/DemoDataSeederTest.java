package ca.yorku.greendriveev.analytics;

import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import ca.yorku.greendriveev.analytics.service.DemoDataSeeder;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

// the extra property gives this class its own context, and so its own empty database
@SpringBootTest(properties = "app.test.context=demo-seed")
@ActiveProfiles("test")
class DemoDataSeederTest {

    @Autowired VehicleRepository vehicles;
    @Autowired OrderRepository orders;
    @Autowired SiteEventRepository events;
    @Autowired UserRepository users;
    @Autowired CartRepository carts;
    @Autowired PasswordEncoder encoder;
    @Autowired JdbcTemplate jdbc;

    private void seed(boolean enabled) {
        new DemoDataSeeder(enabled, vehicles, orders, events, users, carts, encoder, jdbc)
                .run(new DefaultApplicationArguments());
    }

    @Test
    void seedsOnlyWhenEnabled_andOnlyOnce() {
        vehicles.save(new Vehicle("Tesla", "Model 3", 2022, 40000, 30000, "Sedan", "h", null));

        seed(false);
        assertEquals(0, orders.count());
        assertEquals(0, events.count());

        seed(true);
        long orderCount = orders.count();
        long eventCount = events.count();
        assertTrue(orderCount > 0);
        assertTrue(eventCount > 0);

        seed(true);
        assertEquals(orderCount, orders.count());
        assertEquals(eventCount, events.count());
    }
}
