package ca.yorku.greendriveev.admin;

import ca.yorku.greendriveev.admin.service.AdminSeeder;
import ca.yorku.greendriveev.identity.service.JwtService;
import ca.yorku.greendriveev.model.Role;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.repository.CartRepository;
import ca.yorku.greendriveev.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccessTest {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CartRepository carts;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwt;

    private String token(Role role) {
        User u = new User();
        u.setName("T");
        u.setEmail(UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        u.setRole(role);
        return "Bearer " + jwt.generateToken(users.save(u));
    }

    private void seed(String email, String password) {
        new AdminSeeder(users, carts, encoder, email, password).run(new DefaultApplicationArguments());
    }

    @Test
    void noToken_is401() throws Exception {
        mvc.perform(get("/api/v1/admin/anything")).andExpect(status().isUnauthorized());
    }

    @Test
    void customer_is403_inStandardErrorFormat() throws Exception {
        mvc.perform(get("/api/v1/admin/anything").header("Authorization", token(Role.CUSTOMER)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void admin_getsPastSecurity() throws Exception {
        mvc.perform(get("/api/v1/admin/anything").header("Authorization", token(Role.ADMIN)))
            .andExpect(status().isNotFound());
    }

    @Test
    void seeder_createsAdminOnce_withCartAndHashedPassword() {
        String email = "boss-" + UUID.randomUUID() + "@example.com";
        String password = UUID.randomUUID().toString();
        seed(email, password);
        User admin = users.findByEmailIgnoreCase(email).orElseThrow();
        assertEquals(Role.ADMIN, admin.getRole());
        assertTrue(encoder.matches(password, admin.getPasswordHash()));
        assertTrue(carts.findByUserId(admin.getId()).isPresent());

        long count = users.count();
        seed(email, "a-different-password");
        assertEquals(count, users.count());
        assertTrue(encoder.matches(password, users.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()));
    }

    @Test
    void seeder_doesNothing_withoutBothVariables_orWithShortPassword() {
        long count = users.count();
        seed("", "long-enough-password");
        seed("nobody@example.com", "");
        seed("nobody@example.com", "short");
        assertEquals(count, users.count());
    }

    @Test
    void seeder_doesNotPromoteExistingCustomer() {
        User u = new User();
        u.setName("C");
        u.setEmail("cust-" + UUID.randomUUID() + "@example.com");
        u.setPasswordHash("x");
        users.save(u);
        seed(u.getEmail(), "long-enough-password");
        assertEquals(Role.CUSTOMER, users.findByEmailIgnoreCase(u.getEmail()).orElseThrow().getRole());
    }
}
