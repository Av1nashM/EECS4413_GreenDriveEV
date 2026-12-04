package ca.yorku.greendriveev.checkout;

import ca.yorku.greendriveev.model.Cart;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.repository.CartRepository;
import ca.yorku.greendriveev.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Guest checkout. POST /api/auth/guest creates a throw-away account with its own cart so that a
 * visitor can shop and check out without registering. Nobody can log in to it: its password is a
 * random value that is never shown. Guests cannot post ratings or reviews.
 */
@RestController
@CrossOrigin(origins = "*")
public class GuestController {

    private final UserRepository users;
    private final CartRepository carts;
    private final PasswordEncoder encoder;

    public GuestController(UserRepository users, CartRepository carts, PasswordEncoder encoder) {
        this.users = users;
        this.carts = carts;
        this.encoder = encoder;
    }

    @PostMapping("/api/auth/guest")
    @Transactional
    public ResponseEntity<?> createGuest() {
        User u = new User();
        u.setName("Guest");
        u.setEmail("guest-" + UUID.randomUUID() + GuestAccounts.DOMAIN);
        u.setPasswordHash(encoder.encode(UUID.randomUUID().toString()));
        User saved = users.save(u);

        Cart cart = new Cart();
        cart.setUser(saved);
        carts.save(cart);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("userId", saved.getId());
        body.put("name", saved.getName());
        body.put("email", saved.getEmail());
        body.put("guest", true);
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }
}
