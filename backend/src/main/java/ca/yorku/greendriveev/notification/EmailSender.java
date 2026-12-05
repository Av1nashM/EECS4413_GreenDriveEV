package ca.yorku.greendriveev.notification;

/**
 * Sends one plain-text email. Implementations must return quickly and must never throw,
 * so a mail problem can never break sign-up or checkout.
 */
public interface EmailSender {

    void send(String toEmail, String toName, String subject, String text);
}
