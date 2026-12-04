package ca.yorku.greendriveev.admin.service;

import ca.yorku.greendriveev.model.Cart;
import ca.yorku.greendriveev.model.Role;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.repository.CartRepository;
import ca.yorku.greendriveev.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Creates the first administrator from the ADMIN_EMAIL and ADMIN_PASSWORD environment variables.
 * Does nothing unless both are set, and never changes an account that already exists.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

    private final UserRepository users;
    private final CartRepository carts;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public AdminSeeder(UserRepository users, CartRepository carts, PasswordEncoder encoder,
                       @Value("${ADMIN_EMAIL:}") String email,
                       @Value("${ADMIN_PASSWORD:}") String password) {
        this.users = users;
        this.carts = carts;
        this.encoder = encoder;
        this.email = email;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        // 72 = BCrypt's input limit
        if (password.length() < 8 || password.length() > 72) {
            log.warn("Admin account not created: ADMIN_PASSWORD must be 8 to 72 characters.");
            return;
        }
        String address = email.trim().toLowerCase(Locale.ROOT);
        var existing = users.findByEmailIgnoreCase(address);
        if (existing.isPresent()) {
            if (existing.get().getRole() != Role.ADMIN) {
                log.warn("ADMIN_EMAIL belongs to an existing non-admin account; it was left unchanged.");
            }
            return;
        }

        User admin = new User();
        admin.setName("Administrator");
        admin.setEmail(address);
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole(Role.ADMIN);

        Cart cart = new Cart();
        cart.setUser(users.save(admin));
        carts.save(cart);
        log.info("Administrator account created from ADMIN_EMAIL.");
    }
}
