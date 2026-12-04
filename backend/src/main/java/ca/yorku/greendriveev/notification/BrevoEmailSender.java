package ca.yorku.greendriveev.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Sends email through Brevo's HTTPS API. Render's free tier blocks outbound SMTP ports,
 * so mail goes over a normal HTTPS request instead of SMTP.
 *
 * Configured only through environment variables: BREVO_API_KEY, MAIL_FROM_EMAIL and
 * MAIL_FROM_NAME. When the key or sender is missing (tests, local development) nothing is
 * sent and a log line says the email was skipped. Sending happens on a background thread
 * and every failure is logged, never thrown.
 */
@Component
public class BrevoEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailSender.class);
    private static final URI BREVO_URI = URI.create("https://api.brevo.com/v3/smtp/email");

    private final String apiKey;
    private final String fromEmail;
    private final String fromName;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public BrevoEmailSender(@Value("${BREVO_API_KEY:}") String apiKey,
                            @Value("${MAIL_FROM_EMAIL:}") String fromEmail,
                            @Value("${MAIL_FROM_NAME:GreenDriveEV}") String fromName) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.fromEmail = fromEmail == null ? "" : fromEmail.trim();
        this.fromName = fromName == null || fromName.isBlank() ? "GreenDriveEV" : fromName.trim();
    }

    public boolean isEnabled() {
        return !apiKey.isEmpty() && !fromEmail.isEmpty();
    }

    @Override
    public void send(String toEmail, String toName, String subject, String text) {
        if (toEmail == null || toEmail.isBlank()) {
            return;
        }
        if (!isEnabled()) {
            log.info("Email skipped (BREVO_API_KEY or MAIL_FROM_EMAIL not set): to={} subject=\"{}\"",
                    toEmail, subject);
            return;
        }
        String payload = buildPayload(fromEmail, fromName, toEmail, toName, subject, text);
        try {
            executor.submit(() -> post(toEmail, subject, payload));
        } catch (RuntimeException e) {
            log.warn("Email not queued: to={} subject=\"{}\": {}", toEmail, subject, e.toString());
        }
    }

    private void post(String toEmail, String subject, String payload) {
        try {
            HttpRequest request = HttpRequest.newBuilder(BREVO_URI)
                    .timeout(Duration.ofSeconds(15))
                    .header("api-key", apiKey)
                    .header("accept", "application/json")
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 == 2) {
                log.info("Email sent: to={} subject=\"{}\"", toEmail, subject);
            } else {
                log.warn("Email failed: to={} subject=\"{}\" status={} body={}",
                        toEmail, subject, response.statusCode(), response.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Email interrupted: to={} subject=\"{}\"", toEmail, subject);
        } catch (Exception e) {
            log.warn("Email failed: to={} subject=\"{}\": {}", toEmail, subject, e.toString());
        }
    }

    /** Builds the Brevo JSON body. Package-private for tests. */
    static String buildPayload(String fromEmail, String fromName, String toEmail, String toName,
                               String subject, String text) {
        String recipientName = toName == null || toName.isBlank() ? toEmail : toName;
        return "{\"sender\":{\"name\":" + json(fromName) + ",\"email\":" + json(fromEmail) + "},"
                + "\"to\":[{\"email\":" + json(toEmail) + ",\"name\":" + json(recipientName) + "}],"
                + "\"subject\":" + json(subject) + ","
                + "\"textContent\":" + json(text) + "}";
    }

    static String json(String value) {
        if (value == null) {
            return "\"\"";
        }
        StringBuilder sb = new StringBuilder(value.length() + 2).append('"');
        for (char c : value.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }
}
