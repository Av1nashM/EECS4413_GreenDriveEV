package ca.yorku.greendriveev.checkout;

import ca.yorku.greendriveev.model.*;
import ca.yorku.greendriveev.notification.NotificationService;
import ca.yorku.greendriveev.repository.*;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checkout and order history.
 *
 *   POST /api/checkout?userId=1     PB18 card + PB19 shipping + PB20 validation; places the order
 *   GET  /api/orders?userId=1       the user's orders
 *   GET  /api/orders/{id}?userId=1  one order (404 if it belongs to someone else)
 *
 * Security rules (PB20): every field is validated here on the server; prices, tax and totals
 * are recomputed from the database (never taken from the client); the full card number and CVV
 * are never stored or logged, only the brand and last four digits; responses are not cacheable.
 * Payment itself is simulated: there is no real payment gateway in this course project.
 */
@RestController
@CrossOrigin(origins = "*")
public class CheckoutController {

    private final CartRepository carts;
    private final CartItemRepository cartItems;
    private final UserRepository users;
    private final OrderRepository orders;
    private final PaymentService payments;
    private final NotificationService notifications;

    public CheckoutController(CartRepository carts, CartItemRepository cartItems,
                              UserRepository users, OrderRepository orders, PaymentService payments,
                              NotificationService notifications) {
        this.carts = carts;
        this.cartItems = cartItems;
        this.users = users;
        this.orders = orders;
        this.payments = payments;
        this.notifications = notifications;
    }

    /** email is required for guests (where to send the confirmation); registered users may omit it. */
    /**
     * billing is optional: leave it out when it is the same as shipping (UC P3).
     */
    public record CheckoutRequest(CheckoutValidator.Shipping shipping, CheckoutValidator.Shipping billing,
                                  CheckoutValidator.Payment payment, String email) {}

    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @PostMapping("/api/checkout")
    @Transactional
    public ResponseEntity<?> checkout(@RequestParam Long userId, @RequestBody(required = false) CheckoutRequest body) {
        User user = users.findById(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Cart cart = carts.findByUserId(userId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Cart not found"));

        // Validate input first; this never touches the database.
        CheckoutValidator.Result check = CheckoutValidator.validate(
            body == null ? null : body.shipping(),
            body == null ? null : body.billing(),
            body == null ? null : body.payment());
        boolean guest = GuestAccounts.isGuest(user);
        String contactEmail = guest ? (body == null ? null : body.email()) : user.getEmail();
        if (guest) {
            String emailError = CheckoutValidator.validateEmail(contactEmail);
            if (emailError != null) check.errors().put("email", emailError);
            else contactEmail = contactEmail.trim();
        }
        if (!check.valid()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", "Please correct the highlighted fields.");
            err.put("fieldErrors", check.errors());
            return noStore(ResponseEntity.badRequest()).body(err);
        }

        List<CartItem> lines = cartItems.findByCartId(cart.getId()).stream()
            .sorted(Comparator.comparing(CartItem::getId)).toList();
        if (lines.isEmpty()) {
            return noStore(ResponseEntity.badRequest()).body(Map.of("error", "Your cart is empty."));
        }

        // UC P4: the simulated gateway approves two requests and denies every third one.
        // A denied payment leaves the cart untouched so the customer can try again.
        if (!payments.authorize()) {
            Map<String, Object> denied = new LinkedHashMap<>();
            denied.put("error", PaymentService.DENIED_MESSAGE);
            denied.put("code", "PAYMENT_DENIED");
            return noStore(ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED)).body(denied);
        }

        // Prices always come from the database.
        Order order = new Order();
        order.setUser(user);
        double subtotal = 0;
        for (CartItem ci : lines) {
            Vehicle v = ci.getVehicle();
            double unit = v.getPrice() + ci.getCustomizationCost();
            double lineTotal = TaxCalculator.round2(unit * ci.getQuantity());
            OrderItem oi = new OrderItem();
            oi.setVehicle(v);
            oi.setVehicleName(v.getYear() + " " + v.getMake() + " " + v.getModel());
            oi.setUnitPrice(unit);
            oi.setQuantity(ci.getQuantity());
            oi.setCustomizationJson(ci.getCustomizationJson());
            oi.setLineTotal(lineTotal);
            order.addItem(oi);
            subtotal += lineTotal;
        }
        subtotal = TaxCalculator.round2(subtotal);

        CheckoutValidator.Shipping s = check.shipping();
        double rate = TaxCalculator.rate(s.province());
        double tax = TaxCalculator.round2(subtotal * rate);

        order.setSubtotal(subtotal);
        order.setTaxRate(rate);
        order.setTax(tax);
        order.setTotal(TaxCalculator.round2(subtotal + tax));
        order.setShipFullName(s.fullName());
        order.setShipPhone(s.phone());
        order.setShipAddress1(s.address1());
        order.setShipAddress2(s.address2());
        order.setShipCity(s.city());
        order.setShipProvince(s.province());
        order.setShipPostalCode(s.postalCode());
        order.setShipCountry(s.country());
        order.setCardBrand(check.cardBrand());
        order.setCardLast4(check.cardLast4());
        order.setCardholderName(check.cardholderName());
        order.setContactEmail(contactEmail);
        CheckoutValidator.Shipping b = check.billing();
        order.setBilling(new Address(b.fullName(), b.phone(), b.address1(), b.address2(),
            b.city(), b.province(), b.postalCode(), b.country()));

        Order saved = orders.save(order);
        cartItems.deleteAll(lines); // the cart is emptied once the order exists
        notifications.orderConfirmed(saved);

        return noStore(ResponseEntity.status(HttpStatus.CREATED)).body(toResponse(saved));
    }

    @GetMapping("/api/orders")
    @Transactional(readOnly = true)
    public ResponseEntity<?> listOrders(@RequestParam Long userId) {
        if (!users.existsById(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        List<Map<String, Object>> out = orders.findByUserIdOrderByCreatedAtDescIdDesc(userId)
            .stream().map(this::toResponse).toList();
        return noStore(ResponseEntity.ok()).body(out);
    }

    @GetMapping("/api/orders/{orderId}")
    @Transactional(readOnly = true)
    public ResponseEntity<?> getOrder(@RequestParam Long userId, @PathVariable Long orderId) {
        Order o = orders.findById(orderId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        // 404 rather than 403 so order ids of other users are not revealed.
        if (!o.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        return noStore(ResponseEntity.ok()).body(toResponse(o));
    }

    private static ResponseEntity.BodyBuilder noStore(ResponseEntity.BodyBuilder b) {
        return b.cacheControl(CacheControl.noStore());
    }

    private Map<String, Object> toResponse(Order o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", o.getId());
        m.put("message", PaymentService.APPROVED_MESSAGE);
        m.put("status", o.getStatus());
        m.put("email", o.getContactEmail());
        m.put("createdAt", o.getCreatedAt().format(ISO));
        m.put("items", o.getItems().stream().map(i -> {
            Map<String, Object> im = new LinkedHashMap<>();
            im.put("vehicleId", i.getVehicle().getId());
            im.put("vehicleName", i.getVehicleName());
            im.put("unitPrice", i.getUnitPrice());
            im.put("quantity", i.getQuantity());
            im.put("customizationJson", i.getCustomizationJson());
            im.put("lineTotal", i.getLineTotal());
            return im;
        }).toList());
        m.put("subtotal", o.getSubtotal());
        m.put("taxRate", o.getTaxRate());
        m.put("tax", o.getTax());
        m.put("total", o.getTotal());
        Map<String, Object> ship = new LinkedHashMap<>();
        ship.put("fullName", o.getShipFullName());
        ship.put("phone", o.getShipPhone());
        ship.put("address1", o.getShipAddress1());
        ship.put("address2", o.getShipAddress2());
        ship.put("city", o.getShipCity());
        ship.put("province", o.getShipProvince());
        ship.put("postalCode", o.getShipPostalCode());
        ship.put("country", o.getShipCountry());
        m.put("shipping", ship);
        Address bill = o.getBilling();
        if (bill != null) {
            Map<String, Object> bm = new LinkedHashMap<>();
            bm.put("fullName", bill.getFullName());
            bm.put("address1", bill.getAddress1());
            bm.put("address2", bill.getAddress2());
            bm.put("city", bill.getCity());
            bm.put("province", bill.getProvince());
            bm.put("postalCode", bill.getPostalCode());
            bm.put("country", bill.getCountry());
            m.put("billing", bm);
        }
        Map<String, Object> pay = new LinkedHashMap<>();
        pay.put("cardBrand", o.getCardBrand());
        pay.put("cardLast4", o.getCardLast4());
        pay.put("cardholderName", o.getCardholderName());
        m.put("payment", pay);
        return m;
    }
}
