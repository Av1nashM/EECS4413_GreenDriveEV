package ca.yorku.greendriveev.analytics.tracking;

import ca.yorku.greendriveev.analytics.entity.EventType;
import ca.yorku.greendriveev.analytics.service.EventRecorder;
import ca.yorku.greendriveev.identity.service.TokenClaims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * PB27: records usage events by watching successful requests, so no other controller has to change.
 * It runs after the security chain, never alters a response, and swallows its own failures.
 */
@Component
public class EventTrackingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(EventTrackingFilter.class);
    private static final Pattern VEHICLE = Pattern.compile("/api(?:/v1)?/vehicles/(\\d{1,18})");

    private final EventRecorder recorder;

    public EventTrackingFilter(EventRecorder recorder) {
        this.recorder = recorder;
    }

    record Tracked(EventType type, Long vehicleId) {}

    static Optional<Tracked> classify(String method, String path) {
        if (method.equals("GET")) {
            Matcher vehicle = VEHICLE.matcher(path);
            if (vehicle.matches()) {
                return Optional.of(new Tracked(EventType.VEHICLE_VIEW, Long.valueOf(vehicle.group(1))));
            }
            if (path.equals("/api/v1/vehicles")) {
                return Optional.of(new Tracked(EventType.CATALOGUE_VISIT, null));
            }
        } else if (method.equals("POST")) {
            EventType type = switch (path) {
                case "/api/cart/items" -> EventType.ADD_TO_CART;
                case "/api/checkout" -> EventType.CHECKOUT;
                case "/api/v1/auth/login", "/api/auth/login" -> EventType.LOGIN;
                case "/api/v1/auth/register", "/api/auth/register", "/api/accounts" -> EventType.REGISTRATION;
                default -> null;
            };
            if (type != null) {
                return Optional.of(new Tracked(type, null));
            }
        }
        return Optional.empty();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        chain.doFilter(request, response);

        if (response.getStatus() < 200 || response.getStatus() >= 300) {
            return;
        }
        classify(request.getMethod(), request.getRequestURI()).ifPresent(event -> {
            try {
                recorder.record(event.type(), request.getRequestURI(), event.vehicleId(), userId(request),
                        clientIp(request), String.valueOf(request.getHeader("User-Agent")));
            } catch (RuntimeException e) {
                log.warn("Could not record {} event: {}", event.type(), e.toString());
            }
        });
    }

    /** From the token when there is one; the older cart and checkout API passes ?userId= instead. */
    private static Long userId(HttpServletRequest request) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof TokenClaims claims) {
            return claims.userId();
        }
        String param = request.getParameter("userId");
        return param != null && param.matches("\\d{1,18}") ? Long.valueOf(param) : null;
    }

    /** Render sits behind a proxy, which puts the real client first in X-Forwarded-For. */
    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        return forwarded == null || forwarded.isBlank()
                ? request.getRemoteAddr()
                : forwarded.split(",")[0].trim();
    }
}
