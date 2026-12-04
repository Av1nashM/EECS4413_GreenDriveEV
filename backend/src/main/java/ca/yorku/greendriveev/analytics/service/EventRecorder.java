package ca.yorku.greendriveev.analytics.service;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.entity.SiteEvent;
import ca.yorku.greendriveev.analytics.repository.SiteEventRepository;
import ca.yorku.greendriveev.identity.config.JwtProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
public class EventRecorder {

    private final SiteEventRepository events;
    private final SecretKeySpec hashKey;

    public EventRecorder(SiteEventRepository events, JwtProperties secrets) {
        this.events = events;
        this.hashKey = new SecretKeySpec(secrets.secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    // synchronized so two simultaneous identical requests can't both pass the repeat check
    public synchronized void record(EventType type, String path, Long vehicleId, Long userId, String ip, String userAgent) {
        String visitor = visitorKey(ip, userAgent);
        LocalDateTime now = LocalDateTime.now();
        Duration repeatWindow = repeatWindow(type);
        // Page reloads and React's double effects shouldn't count twice.
        if (repeatWindow != null && events.existsByTypeAndVisitorKeyAndPathAndCreatedAtAfter(
                type, visitor, path, now.minus(repeatWindow))) {
            return;
        }
        events.save(new SiteEvent(type, path, vehicleId, userId, visitor, now));
    }

    private static Duration repeatWindow(EventType type) {
        return switch (type) {
            case VEHICLE_VIEW -> Duration.ofSeconds(5);
            case CATALOGUE_VISIT -> Duration.ofSeconds(30);
            default -> null;
        };
    }

    private String visitorKey(String ip, String userAgent) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hashKey);
            String source = "visitor|" + ip + "|" + userAgent;
            return HexFormat.of().formatHex(mac.doFinal(source.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not hash visitor.", e);
        }
    }
}
