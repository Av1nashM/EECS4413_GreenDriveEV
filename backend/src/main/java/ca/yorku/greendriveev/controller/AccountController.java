package ca.yorku.greendriveev.controller;

import ca.yorku.greendriveev.notification.NotificationService;
import ca.yorku.greendriveev.checkout.CheckoutValidator;
import ca.yorku.greendriveev.checkout.GuestAccounts;
import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * UC P2: create an account from the checkout page.
 *
 *   POST /api/accounts                 name, email, password + default shipping and billing information
 *   GET  /api/accounts/{id}/profile    the saved defaults, used to pre-fill the checkout form
 *
 * The defaults are validated with the same rules as checkout. Billing may be omitted when it is
 * the same as shipping.
 */
@RestController
@CrossOrigin(origins = "*")
public class AccountController {

    private final UserRepository users;
    private final CartRepository carts;
    private final AccountProfileRepository profiles;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;

    public AccountController(UserRepository users, CartRepository carts,
                             AccountProfileRepository profiles, PasswordEncoder encoder,
                             NotificationService notifications) {
        this.users = users;
        this.carts = carts;
        this.profiles = profiles;
        this.encoder = encoder;
        this.notifications = notifications;
    }

    public record CreateAccountRequest(String name, String email, String password,
                                       CheckoutValidator.Shipping shipping, CheckoutValidator.Shipping billing) {}

    @PostMapping("/api/accounts")
    @Transactional
    public ResponseEntity<?> create(@RequestBody(required = false) CreateAccountRequest body) {
        if (body == null) return bad("Account details are required.", Map.of());

        Map<String, String> errors = new LinkedHashMap<>();

        String name = body.name() == null ? "" : body.name().trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) errors.put("accountName", "Account name is required.");
        else if (name.length() > 100) errors.put("accountName", "Account name is too long.");

        String email = body.email() == null ? "" : body.email().trim().toLowerCase();
        String emailError = CheckoutValidator.validateEmail(email);
        if (emailError != null) errors.put("accountEmail", emailError);
        else if (email.endsWith(GuestAccounts.DOMAIN)) errors.put("accountEmail", "Enter a valid email address.");

        String password = body.password();
        if (password == null || password.length() < 8) errors.put("accountPassword", "Password must be at least 8 characters.");
        else if (password.length() > 72) errors.put("accountPassword", "Password must be at most 72 characters.");

        CheckoutValidator.Shipping ship = null;
        CheckoutValidator.Shipping bill = null;
        if (body.shipping() == null) {
            errors.put("shipping", "Default shipping information is required.");
        } else {
            ship = CheckoutValidator.validateAddress(body.shipping(), "", true, errors);
            bill = body.billing() == null ? ship
                : CheckoutValidator.validateAddress(body.billing(), "billing.", false, errors);
        }

        if (!errors.isEmpty()) return bad("Please correct the highlighted fields.", errors);

        if (users.existsByEmailIgnoreCase(email)) {
            Map<String, String> fe = Map.of("accountEmail", "An account with this email already exists.");
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", "An account with this email already exists.", "fieldErrors", fe));
        }

        User u = new User();
        u.setName(name);
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        User saved = users.save(u);

        Cart cart = new Cart();
        cart.setUser(saved);
        carts.save(cart);

        AccountProfile profile = new AccountProfile();
        profile.setUser(saved);
        profile.setShipping(toAddress(ship));
        profile.setBilling(toAddress(bill));
        profiles.save(profile);

        notifications.accountCreated(saved.getName(), saved.getEmail());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("userId", saved.getId());
        out.put("name", saved.getName());
        out.put("email", saved.getEmail());
        return ResponseEntity.status(HttpStatus.CREATED).body(out);
    }

    @GetMapping("/api/accounts/{userId}/profile")
    @Transactional(readOnly = true)
    public Map<String, Object> profile(@PathVariable Long userId) {
        User u = users.findById(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        AccountProfile p = profiles.findByUserId(u.getId()).orElse(null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("shipping", p == null ? null : toMap(p.getShipping()));
        out.put("billing", p == null ? null : toMap(p.getBilling()));
        return out;
    }

    private static ResponseEntity<Map<String, Object>> bad(String message, Map<String, String> fields) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", message);
        if (!fields.isEmpty()) m.put("fieldErrors", fields);
        return ResponseEntity.badRequest().body(m);
    }

    private static Address toAddress(CheckoutValidator.Shipping s) {
        return new Address(s.fullName(), s.phone(), s.address1(), s.address2(),
            s.city(), s.province(), s.postalCode(), s.country());
    }

    private static Map<String, Object> toMap(Address a) {
        if (a == null) return null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("fullName", a.getFullName());
        m.put("phone", a.getPhone());
        m.put("address1", a.getAddress1());
        m.put("address2", a.getAddress2());
        m.put("city", a.getCity());
        m.put("province", a.getProvince());
        m.put("postalCode", a.getPostalCode());
        m.put("country", a.getCountry());
        return m;
    }
}
