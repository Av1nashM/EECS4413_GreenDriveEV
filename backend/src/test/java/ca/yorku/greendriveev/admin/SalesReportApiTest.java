package ca.yorku.greendriveev.admin;

import ca.yorku.greendriveev.identity.service.JwtService;
import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SalesReportApiTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired OrderRepository orders;
    @Autowired JwtService jwt;
    @Autowired JdbcTemplate jdbc;

    private User user(Role role) {
        User u = new User();
        u.setName("T");
        u.setEmail(UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        u.setRole(role);
        return users.save(u);
    }

    private void order(User buyer, Vehicle v, int quantity, String when) {
        Order o = new Order();
        o.setUser(buyer);
        o.setShipFullName("A");
        o.setShipPhone("416-555-0100");
        o.setShipAddress1("1 St");
        o.setShipCity("Toronto");
        o.setShipProvince("ON");
        o.setShipPostalCode("M3J 1P3");
        o.setShipCountry("Canada");
        o.setCardBrand("Visa");
        o.setCardLast4("1111");
        o.setCardholderName("A");
        OrderItem item = new OrderItem();
        item.setVehicle(v);
        item.setVehicleName(v.getMake() + " " + v.getModel());
        item.setUnitPrice(v.getPrice());
        item.setQuantity(quantity);
        item.setLineTotal(v.getPrice() * quantity);
        o.addItem(item);
        o = orders.save(o);
        jdbc.update("update orders set created_at = ? where id = ?",
                Timestamp.valueOf(LocalDateTime.parse(when)), o.getId());
    }

    private String admin() {
        return "Bearer " + jwt.generateToken(user(Role.ADMIN));
    }

    @Test
    void monthlyReport_totalsOnlyThatMonth() throws Exception {
        User buyer = user(Role.CUSTOMER);
        Vehicle cheap = vehicles.save(new Vehicle("Nissan", "Leaf", 2019, 20000, 40000, "Hatchback", "h", null));
        Vehicle dear = vehicles.save(new Vehicle("Tesla", "Model Y", 2023, 60000, 100, "SUV", "h", null));
        order(buyer, cheap, 2, "2001-05-01T00:00:00");
        order(buyer, dear, 1, "2001-05-31T23:59:59");
        order(buyer, dear, 5, "2001-06-01T00:00:00");
        order(buyer, cheap, 5, "2001-04-30T23:59:59");

        mvc.perform(get("/api/v1/admin/reports/sales?year=2001&month=5").header("Authorization", admin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderCount").value(2))
            .andExpect(jsonPath("$.vehiclesSold").value(3))
            .andExpect(jsonPath("$.revenue").value(100000.0))
            .andExpect(jsonPath("$.vehicles", hasSize(2)))
            .andExpect(jsonPath("$.vehicles[0].name").value("Tesla Model Y"))
            .andExpect(jsonPath("$.vehicles[1].quantity").value(2))
            .andExpect(jsonPath("$.vehicles[1].revenue").value(40000.0));
    }

    @Test
    void emptyMonth_returnsZeros() throws Exception {
        mvc.perform(get("/api/v1/admin/reports/sales?year=2002&month=1").header("Authorization", admin()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.orderCount").value(0))
            .andExpect(jsonPath("$.revenue").value(0.0))
            .andExpect(jsonPath("$.vehicles", hasSize(0)));
    }

    @Test
    void badPeriod_is400() throws Exception {
        for (String query : new String[] {"year=2001&month=13", "year=2001", "year=abc&month=1"}) {
            mvc.perform(get("/api/v1/admin/reports/sales?" + query).header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        }
    }

    @Test
    void report_requiresAdmin() throws Exception {
        mvc.perform(get("/api/v1/admin/reports/sales")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/reports/sales")
                .header("Authorization", "Bearer " + jwt.generateToken(user(Role.CUSTOMER))))
            .andExpect(status().isForbidden());
    }
}
