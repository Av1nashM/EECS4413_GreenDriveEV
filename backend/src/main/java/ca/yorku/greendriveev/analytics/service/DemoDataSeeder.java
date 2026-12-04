package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Made-up orders and events so the admin reports aren't empty in a demo. Runs only when DEMO_SEED=true,
 * and only fills a table that is completely empty. It never creates vehicles.
 */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    static final String DEMO_EMAIL = "demo-customer@demo.greendrive.invalid";

    private final boolean enabled;
    private final VehicleRepository vehicles;
    private final OrderRepository orders;
    private final SiteEventRepository events;
    private final UserRepository users;
    private final CartRepository carts;
    private final PasswordEncoder encoder;
    private final JdbcTemplate jdbc;

    public DemoDataSeeder(@Value("${DEMO_SEED:false}") boolean enabled, VehicleRepository vehicles,
                          OrderRepository orders, SiteEventRepository events, UserRepository users,
                          CartRepository carts, PasswordEncoder encoder, JdbcTemplate jdbc) {
        this.enabled = enabled;
        this.vehicles = vehicles;
        this.orders = orders;
        this.events = events;
        this.users = users;
        this.carts = carts;
        this.encoder = encoder;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        List<Vehicle> stock = vehicles.findAll(Sort.by("id")).stream().limit(5).toList();
        if (stock.isEmpty()) {
            log.warn("DEMO_SEED: no vehicles in the database, nothing to seed.");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (orders.count() == 0) {
            seedOrders(stock, now);
        }
        if (events.count() == 0) {
            seedEvents(stock, now);
        }
    }

    private void seedOrders(List<Vehicle> stock, LocalDateTime now) {
        User buyer = demoBuyer();
        int[] daysAgo = {0, 1, 2, 3, 5, 6, 9, 11, 16, 23, 38};
        for (int i = 0; i < daysAgo.length; i++) {
            Vehicle v = stock.get(i % stock.size());
            Order saved = orders.saveAndFlush(order(buyer, v, i % 4 == 0 ? 2 : 1));
            LocalDateTime placed = now.minusDays(daysAgo[i]).minusMinutes(5);
            jdbc.update("update orders set created_at = ? where id = ?", Timestamp.valueOf(placed), saved.getId());
        }
        log.info("DEMO_SEED: added {} demo orders.", daysAgo.length);
    }

    private User demoBuyer() {
        return users.findByEmailIgnoreCase(DEMO_EMAIL).orElseGet(() -> {
            User u = new User();
            u.setName("Demo Customer");
            u.setEmail(DEMO_EMAIL);
            u.setPasswordHash(encoder.encode(UUID.randomUUID().toString())); // nobody can sign in
            u = users.save(u);
            Cart cart = new Cart();
            cart.setUser(u);
            carts.save(cart);
            return u;
        });
    }

    private static Order order(User buyer, Vehicle v, int quantity) {
        double subtotal = v.getPrice() * quantity;
        double tax = Math.round(subtotal * 13) / 100.0;
        Order o = new Order();
        o.setUser(buyer);
        o.setSubtotal(subtotal);
        o.setTaxRate(0.13);
        o.setTax(tax);
        o.setTotal(subtotal + tax);
        o.setShipFullName("Demo Customer");
        o.setShipPhone("416-555-0100");
        o.setShipAddress1("4700 Keele St");
        o.setShipCity("Toronto");
        o.setShipProvince("ON");
        o.setShipPostalCode("M3J 1P3");
        o.setShipCountry("Canada");
        o.setCardBrand("Visa");
        o.setCardLast4("0000");
        o.setCardholderName("Demo Customer");
        OrderItem item = new OrderItem();
        item.setVehicle(v);
        item.setVehicleName(VehicleNames.name(v));
        item.setUnitPrice(v.getPrice());
        item.setQuantity(quantity);
        item.setLineTotal(subtotal);
        o.addItem(item);
        return o;
    }

    /** Two weeks of visits: the first vehicle gains interest, the second loses it. */
    private void seedEvents(List<Vehicle> stock, LocalDateTime now) {
        List<SiteEvent> seeded = new ArrayList<>();
        for (int day = 0; day < 14; day++) {
            for (int visitor = 0; visitor < 6; visitor++) {
                int index = visitor % stock.size();
                if (day < 7 && visitor % 2 == 0) index = 0;
                if (day >= 7 && visitor % 2 == 1) index = 1 % stock.size();
                Long vehicleId = stock.get(index).getId();
                String key = "demo-" + day + "-" + visitor;
                LocalDateTime at = now.minusDays(day).minusMinutes(2 + visitor);

                seeded.add(event(EventType.CATALOGUE_VISIT, null, key, at.minusSeconds(30)));
                seeded.add(event(EventType.VEHICLE_VIEW, vehicleId, key, at));
                if (visitor < 3) seeded.add(event(EventType.ADD_TO_CART, null, key, at.plusSeconds(20)));
                if (visitor == 0) seeded.add(event(EventType.CHECKOUT, null, key, at.plusSeconds(40)));
                if (visitor == 1) seeded.add(event(EventType.LOGIN, null, key, at.plusSeconds(10)));
                if (visitor == 2 && day % 3 == 0) seeded.add(event(EventType.REGISTRATION, null, key, at.plusSeconds(10)));
            }
        }
        events.saveAll(seeded);
        log.info("DEMO_SEED: added {} demo events.", seeded.size());
    }

    private static SiteEvent event(EventType type, Long vehicleId, String visitor, LocalDateTime at) {
        return new SiteEvent(type, "/demo", vehicleId, null, visitor, at);
    }
}
