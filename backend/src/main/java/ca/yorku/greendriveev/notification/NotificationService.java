package ca.yorku.greendriveev.notification;

import ca.yorku.greendriveev.model.Order;
import ca.yorku.greendriveev.model.OrderItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Builds the confirmation emails (account created, order confirmed) and hands them to the
 * EmailSender. Never throws: a mail problem must not fail sign-up or checkout.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final EmailSender sender;

    public NotificationService(EmailSender sender) {
        this.sender = sender;
    }

    /** "Your account was created" email, sent after a successful registration. */
    public void accountCreated(String name, String email) {
        try {
            String first = firstName(name);
            String text = """
                    Hi %s,

                    Welcome to GreenDriveEV! Your account was created with this email address.

                    You can now browse our electric vehicles, save vehicles to your cart, book test drives and check out.

                    If you didn't create this account, you can ignore this email.

                    - The GreenDriveEV team
                    """.formatted(first);
            sender.send(email, name, "Welcome to GreenDriveEV, " + first + "!", text);
        } catch (RuntimeException e) {
            log.warn("Could not send the account email to {}: {}", email, e.toString());
        }
    }

    /** "Order confirmed" email, sent after the order is saved. Only the card's last 4 digits appear. */
    public void orderConfirmed(Order order) {
        String to = order == null ? null : order.getContactEmail();
        try {
            if (to == null || to.isBlank()) {
                return;
            }
            StringBuilder items = new StringBuilder();
            for (OrderItem item : order.getItems()) {
                items.append(String.format(Locale.CANADA, "  - %s x %d: %s%n",
                        item.getVehicleName(), item.getQuantity(), money(item.getLineTotal())));
            }
            String address2 = order.getShipAddress2() == null || order.getShipAddress2().isBlank()
                    ? "" : "\n" + order.getShipAddress2();
            String text = """
                    Hi %s,

                    Thank you for your order! Your payment was approved.

                    Order number: %d

                    Vehicles:
                    %s
                    Subtotal: %s
                    Tax: %s
                    Total: %s
                    Paid with: %s ending in %s

                    Shipping to:
                    %s
                    %s%s
                    %s, %s %s
                    %s

                    - The GreenDriveEV team
                    """.formatted(
                    firstName(order.getShipFullName()),
                    order.getId(),
                    items,
                    money(order.getSubtotal()), money(order.getTax()), money(order.getTotal()),
                    order.getCardBrand(), order.getCardLast4(),
                    order.getShipFullName(),
                    order.getShipAddress1(), address2,
                    order.getShipCity(), order.getShipProvince(), order.getShipPostalCode(),
                    order.getShipCountry());
            sender.send(to, order.getShipFullName(),
                    "GreenDriveEV order #" + order.getId() + " confirmed", text);
        } catch (RuntimeException e) {
            log.warn("Could not send the order email to {}: {}", to, e.toString());
        }
    }

    private static String firstName(String name) {
        if (name == null || name.isBlank()) {
            return "there";
        }
        return name.trim().split("\\s+")[0];
    }

    private static String money(double amount) {
        return String.format(Locale.CANADA, "$%,.2f", amount);
    }
}
