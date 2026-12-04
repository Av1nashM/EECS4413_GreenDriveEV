package ca.yorku.greendriveev.checkout;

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

import java.time.YearMonth;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CheckoutApiTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CartRepository carts;
    @Autowired CartItemRepository cartItems;
    @Autowired VehicleRepository vehicles;
    @Autowired OrderRepository orders;

    User user;
    Cart cart;
    Vehicle vehicle;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setName("Test User");
        user.setEmail("co-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("x");
        user = users.save(user);
        cart = new Cart();
        cart.setUser(user);
        cart = carts.save(cart);
        vehicle = vehicles.save(new Vehicle("Tesla", "Model 3", 2023, 40000.0, 1000, "Sedan", "h", null));
    }

    private void addToCart(int qty, double customizationCost) {
        CartItem ci = new CartItem();
        ci.setCart(cart);
        ci.setVehicle(vehicle);
        ci.setQuantity(qty);
        ci.setCustomizationCost(customizationCost);
        cartItems.save(ci);
    }

    private String body(String card, String province) {
        YearMonth ym = YearMonth.now().plusYears(2);
        return """
            {"shipping":{"fullName":"Jane Doe","phone":"416-555-0199","address1":"4700 Keele St",
              "city":"Toronto","province":"%s","postalCode":"M3J 1P3","country":"Canada"},
             "payment":{"cardholderName":"Jane Doe","cardNumber":"%s","expiryMonth":%d,"expiryYear":%d,"cvv":"123"}}
            """.formatted(province, card, ym.getMonthValue(), ym.getYear());
    }

    @Test
    void checkout_createsOrder_emptiesCart_andComputesTotalsOnServer() throws Exception {
        addToCart(2, 500.0); // (40000 + 500) * 2 = 81000
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(body("4111 1111 1111 1111", "ON")))
            .andExpect(status().isCreated())
            .andExpect(header().string("Cache-Control", containsString("no-store")))
            .andExpect(jsonPath("$.subtotal").value(81000.0))
            .andExpect(jsonPath("$.tax").value(10530.0))
            .andExpect(jsonPath("$.total").value(91530.0))
            .andExpect(jsonPath("$.payment.cardLast4").value("1111"))
            .andExpect(jsonPath("$.payment.cardBrand").value("Visa"))
            .andExpect(jsonPath("$.items", hasSize(1)))
            .andExpect(content().string(not(containsString("4111111111111111"))));

        assertTrue(cartItems.findByCartId(cart.getId()).isEmpty());
        assertEquals(1, orders.findByUserIdOrderByCreatedAtDescIdDesc(user.getId()).size());
    }

    @Test
    void invalidCard_returns400_withFieldErrors_andKeepsCart() throws Exception {
        addToCart(1, 0);
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(body("4111111111111112", "ON")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.cardNumber").exists());
        assertEquals(1, cartItems.findByCartId(cart.getId()).size());
        assertTrue(orders.findByUserIdOrderByCreatedAtDescIdDesc(user.getId()).isEmpty());
    }

    @Test
    void emptyCart_returns400() throws Exception {
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(body("4111111111111111", "ON")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").value("Your cart is empty."));
    }

    @Test
    void missingBody_returns400() throws Exception {
        addToCart(1, 0);
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.shipping").exists());
    }

    @Test
    void unknownUser_returns404() throws Exception {
        mvc.perform(post("/api/checkout").param("userId", "999999")
                .contentType(MediaType.APPLICATION_JSON).content(body("4111111111111111", "ON")))
            .andExpect(status().isNotFound());
    }

    @Test
    void orders_areOnlyVisibleToOwner() throws Exception {
        addToCart(1, 0);
        String json = mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(body("5555555555554444", "AB")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.tax").value(2000.0))
            .andReturn().getResponse().getContentAsString();
        long orderId = ((Number) com.jayway.jsonpath.JsonPath.read(json, "$.orderId")).longValue();

        mvc.perform(get("/api/orders/" + orderId).param("userId", user.getId().toString()))
            .andExpect(status().isOk());
        mvc.perform(get("/api/orders/" + orderId).param("userId", "999999"))
            .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders").param("userId", user.getId().toString()))
            .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
    }
}
