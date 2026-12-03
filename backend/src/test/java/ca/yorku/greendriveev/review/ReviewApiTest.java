package ca.yorku.greendriveev.review;

import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReviewApiTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired OrderRepository orders;

    // The four owner ratings every review must include.
    static final String CATS = "\"winterRange\":3,\"homeCharging\":4,\"softwareUpdates\":5,\"satisfaction\":4";

    User a, b;
    Vehicle v;

    private User newUser(String name) {
        User u = new User();
        u.setName(name);
        u.setEmail("rv-" + UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        return users.save(u);
    }

    @BeforeEach
    void setUp() {
        a = newUser("Alice Anderson");
        b = newUser("Bob");
        v = vehicles.save(new Vehicle("Nissan", "Leaf", 2022, 30000.0, 500, "Hatchback", "h", null));
        buy(a);
        buy(b);
    }

    /** Makes the user a verified owner of v by saving a paid order that contains it. */
    private void buy(User u) {
        Order o = new Order();
        o.setUser(u);
        o.setSubtotal(30000); o.setTaxRate(0.13); o.setTax(3900); o.setTotal(33900);
        o.setShipFullName("Test Owner"); o.setShipPhone("4165551234"); o.setShipAddress1("1 Main St");
        o.setShipCity("Toronto"); o.setShipProvince("ON"); o.setShipPostalCode("M5V 2T6"); o.setShipCountry("Canada");
        o.setCardBrand("VISA"); o.setCardLast4("4242"); o.setCardholderName("Test Owner");
        OrderItem i = new OrderItem();
        i.setVehicle(v); i.setVehicleName("2022 Nissan Leaf"); i.setUnitPrice(30000); i.setQuantity(1); i.setLineTotal(30000);
        o.addItem(i);
        orders.save(o);
    }

    private String url(String tail) { return "/api/vehicles/" + v.getId() + tail; }

    private void rate(User u, String json, int expectedStatus) throws Exception {
        mvc.perform(put(url("/rating")).param("userId", u.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().is(expectedStatus));
    }

    @Test
    void rating_mustBeOneToFive() throws Exception {
        rate(a, "{\"rating\":0}", 400);
        rate(a, "{\"rating\":6}", 400);
        rate(a, "{}", 400);
        rate(a, "{\"rating\":5}", 200);
    }

    @Test
    void ratingTwice_updatesSameRow_andSummaryAverages() throws Exception {
        rate(a, "{\"rating\":2}", 200);
        rate(a, "{\"rating\":4}", 200);
        rate(b, "{\"rating\":5}", 200);
        mvc.perform(get(url("/reviews")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.summary.count").value(2))
            .andExpect(jsonPath("$.summary.average").value(4.5))
            .andExpect(jsonPath("$.summary.distribution.5").value(1))
            .andExpect(jsonPath("$.summary.distribution.4").value(1))
            .andExpect(jsonPath("$.summary.distribution.2").value(0))
            .andExpect(jsonPath("$.reviews", hasSize(0))); // ratings only: nothing written yet
    }

    @Test
    void structuredReview_isValidated_andListed() throws Exception {
        mvc.perform(put(url("/review")).param("userId", a.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":9,\"title\":\"x\",\"comment\":\"short\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.rating").exists())
            .andExpect(jsonPath("$.fieldErrors.title").exists())
            .andExpect(jsonPath("$.fieldErrors.comment").exists())
            .andExpect(jsonPath("$.fieldErrors.winterRange").exists())
            .andExpect(jsonPath("$.fieldErrors.homeCharging").exists())
            .andExpect(jsonPath("$.fieldErrors.softwareUpdates").exists())
            .andExpect(jsonPath("$.fieldErrors.satisfaction").exists());

        mvc.perform(put(url("/review")).param("userId", a.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":4," + CATS + ",\"title\":\"Great commuter\",\"comment\":\"Quiet, smooth and cheap to run.\","
                    + "\"pros\":\"Range\",\"cons\":\"Slow charging\",\"wouldRecommend\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.author").value("Alice A."));

        mvc.perform(get(url("/reviews")).param("userId", a.getId().toString()))
            .andExpect(jsonPath("$.reviews", hasSize(1)))
            .andExpect(jsonPath("$.reviews[0].title").value("Great commuter"))
            .andExpect(jsonPath("$.reviews[0].verifiedPurchase").value(true))
            .andExpect(jsonPath("$.reviews[0].winterRange").value(3))
            .andExpect(jsonPath("$.reviews[0].homeCharging").value(4))
            .andExpect(jsonPath("$.reviews[0].softwareUpdates").value(5))
            .andExpect(jsonPath("$.reviews[0].satisfaction").value(4))
            .andExpect(jsonPath("$.canReview").value(true))
            .andExpect(jsonPath("$.summary.winterRangeAverage").value(3.0))
            .andExpect(jsonPath("$.myReview.rating").value(4))
            .andExpect(jsonPath("$.summary.recommendPercent").value(100));
    }

    @Test
    void quickRating_keepsExistingWrittenReview() throws Exception {
        mvc.perform(put(url("/review")).param("userId", a.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":3," + CATS + ",\"title\":\"Okay car\",\"comment\":\"Does what it says on the tin.\"}"))
            .andExpect(status().isOk());
        rate(a, "{\"rating\":5}", 200);
        mvc.perform(get(url("/reviews")))
            .andExpect(jsonPath("$.reviews[0].rating").value(5))
            .andExpect(jsonPath("$.reviews[0].title").value("Okay car"));
    }

    @Test
    void delete_removesOnlyOwnReview() throws Exception {
        rate(a, "{\"rating\":5}", 200);
        mvc.perform(delete(url("/review")).param("userId", b.getId().toString())).andExpect(status().isNotFound());
        mvc.perform(delete(url("/review")).param("userId", a.getId().toString())).andExpect(status().isOk());
        mvc.perform(get(url("/reviews"))).andExpect(jsonPath("$.summary.count").value(0));
    }

    @Test
    void guests_cannotRateOrReview() throws Exception {
        User g = new User();
        g.setName("Guest");
        g.setEmail("guest-" + UUID.randomUUID() + "@guest.greendrive.invalid");
        g.setPasswordHash("x");
        g = users.save(g);
        rate(g, "{\"rating\":5}", 403);
        mvc.perform(put(url("/review")).param("userId", g.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5," + CATS + ",\"title\":\"Nice\",\"comment\":\"Really nice car.\"}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void nonOwners_cannotRateOrReview() throws Exception {
        User c = newUser("Carol Customer"); // signed-in account that never bought this vehicle
        rate(c, "{\"rating\":5}", 403);
        mvc.perform(put(url("/review")).param("userId", c.getId().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5," + CATS + ",\"title\":\"Nice\",\"comment\":\"Really nice car.\"}"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("OWNERS_ONLY"));
        mvc.perform(get(url("/reviews")).param("userId", c.getId().toString()))
            .andExpect(jsonPath("$.canReview").value(false))
            .andExpect(jsonPath("$.summary.count").value(0));
    }

    @Test
    void anonymousVisitor_canReadButNotReview() throws Exception {
        mvc.perform(get(url("/reviews"))).andExpect(status().isOk()).andExpect(jsonPath("$.canReview").value(false));
        mvc.perform(put(url("/rating")).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
            .andExpect(status().isBadRequest()); // userId is required
    }

    @Test
    void unknownVehicleOrUser_is404() throws Exception {
        mvc.perform(get("/api/vehicles/999999/reviews")).andExpect(status().isNotFound());
        mvc.perform(put(url("/rating")).param("userId", "999999")
                .contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void summaryEndpoint_listsRatedVehicles() throws Exception {
        rate(a, "{\"rating\":4}", 200);
        mvc.perform(get("/api/ratings/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$['" + v.getId() + "'].count").value(1))
            .andExpect(jsonPath("$['" + v.getId() + "'].average").value(4.0));
    }
}
