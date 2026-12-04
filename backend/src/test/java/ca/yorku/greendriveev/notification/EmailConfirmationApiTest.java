package ca.yorku.greendriveev.notification;

import ca.yorku.greendriveev.checkout.PaymentService;
import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.YearMonth;
import java.util.UUID;

import static org.mockito.AdditionalMatchers.and;
import static org.mockito.AdditionalMatchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Confirmation emails are triggered on sign-up and checkout, and a mail failure never breaks them. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailConfirmationApiTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CartRepository carts;
    @Autowired CartItemRepository cartItems;
    @Autowired VehicleRepository vehicles;
    @Autowired PaymentService payments;

    @MockitoBean EmailSender sender;

    @BeforeEach
    void resetPayments() {
        payments.reset(); // first payment is always approved
    }

    private static String email() {
        return "mail-" + UUID.randomUUID() + "@example.com";
    }

    private static String registerBody(String name, String email) {
        return """
            {"name":"%s","email":"%s","password":"Password1"}
            """.formatted(name, email);
    }

    @Test
    void v1Register_sendsWelcomeEmail() throws Exception {
        String email = email();
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Asma Hashar", email)))
            .andExpect(status().isCreated());
        verify(sender).send(eq(email), eq("Asma Hashar"), contains("Welcome"), contains("Hi Asma"));
    }

    @Test
    void oldRegisterEndpoint_usedByReact_alsoSendsWelcomeEmail() throws Exception {
        String email = email();
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Jane Doe", email)))
            .andExpect(status().isCreated());
        verify(sender).send(eq(email), eq("Jane Doe"), contains("Welcome"), anyString());
    }

    @Test
    void duplicateEmail_sendsNothing() throws Exception {
        String email = email();
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("First", email))).andExpect(status().isCreated());
        clearInvocations(sender);
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Second", email))).andExpect(status().isConflict());
        verifyNoInteractions(sender);
    }

    @Test
    void mailFailure_doesNotBreakRegistration() throws Exception {
        doThrow(new RuntimeException("mail down")).when(sender)
            .send(anyString(), anyString(), anyString(), anyString());
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("Asma Hashar", email())))
            .andExpect(status().isCreated());
    }

    @Test
    void checkout_sendsOrderConfirmation_withoutFullCardNumber() throws Exception {
        User user = checkoutUser();
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(checkoutBody()))
            .andExpect(status().isCreated());
        verify(sender).send(eq(user.getEmail()), eq("Jane Doe"), contains("confirmed"),
            and(contains("Total:"), and(contains("ending in 1111"), not(contains("4111111111111111")))));
    }

    @Test
    void mailFailure_doesNotBreakCheckout() throws Exception {
        doThrow(new RuntimeException("mail down")).when(sender)
            .send(anyString(), anyString(), anyString(), anyString());
        User user = checkoutUser();
        mvc.perform(post("/api/checkout").param("userId", user.getId().toString())
                .contentType(MediaType.APPLICATION_JSON).content(checkoutBody()))
            .andExpect(status().isCreated());
    }

    private User checkoutUser() {
        User user = new User();
        user.setName("Jane Doe");
        user.setEmail(email());
        user.setPasswordHash("x");
        user = users.save(user);
        Cart cart = new Cart();
        cart.setUser(user);
        cart = carts.save(cart);
        Vehicle vehicle = vehicles.save(new Vehicle("Tesla", "Model 3", 2023, 40000.0, 1000, "Sedan", "h", null));
        CartItem item = new CartItem();
        item.setCart(cart);
        item.setVehicle(vehicle);
        item.setQuantity(1);
        cartItems.save(item);
        return user;
    }

    private static String checkoutBody() {
        YearMonth ym = YearMonth.now().plusYears(2);
        return """
            {"shipping":{"fullName":"Jane Doe","phone":"416-555-0199","address1":"4700 Keele St",
              "city":"Toronto","province":"ON","postalCode":"M3J 1P3","country":"Canada"},
             "payment":{"cardholderName":"Jane Doe","cardNumber":"4111 1111 1111 1111","expiryMonth":%d,"expiryYear":%d,"cvv":"123"}}
            """.formatted(ym.getMonthValue(), ym.getYear());
    }
}
