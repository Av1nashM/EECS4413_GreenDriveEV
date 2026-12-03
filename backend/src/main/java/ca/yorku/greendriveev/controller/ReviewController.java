package ca.yorku.greendriveev.controller;

import ca.yorku.greendriveev.checkout.GuestAccounts;
import ca.yorku.greendriveev.model.Review;
import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * PB24 structured reviews and PB25 star ratings.
 *
 *   GET    /api/vehicles/{id}/reviews[?userId=]   summary + written reviews (+ the caller's own)
 *   PUT    /api/vehicles/{id}/rating?userId=      PB25 set/change a 1-5 star rating
 *   PUT    /api/vehicles/{id}/review?userId=      PB24 write/edit a structured review
 *   DELETE /api/vehicles/{id}/review?userId=      remove the caller's rating and review
 *   GET    /api/ratings/summary                   average + count for every rated vehicle
 *
 * Only verified owners (a signed-in, non-guest user who has bought that vehicle) can rate or review it.
 * A review rates winter range, home charging, software updates and overall satisfaction (1-5 each).
 *
 * One row per (user, vehicle): rating and review are two views of the same record.
 */
@RestController
@CrossOrigin(origins = "*")
public class ReviewController {

    static final int TITLE_MAX = 120, TITLE_MIN = 3;
    static final int COMMENT_MAX = 2000, COMMENT_MIN = 10;
    static final int LIST_MAX = 500;

    private final ReviewRepository reviews;
    private final UserRepository users;
    private final VehicleRepository vehicles;
    private final OrderItemRepository orderItems;

    public ReviewController(ReviewRepository reviews, UserRepository users,
                            VehicleRepository vehicles, OrderItemRepository orderItems) {
        this.reviews = reviews;
        this.users = users;
        this.vehicles = vehicles;
        this.orderItems = orderItems;
    }

    public record RatingRequest(Integer rating) {}

    public record ReviewRequest(Integer rating, String title, String comment,
                                String pros, String cons, Boolean wouldRecommend,
                                Integer winterRange, Integer homeCharging,
                                Integer softwareUpdates, Integer satisfaction) {}

    private Vehicle vehicle(Long id) {
        return vehicles.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private static ResponseEntity<Map<String, Object>> bad(String message, Map<String, String> fields) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", message);
        if (fields != null && !fields.isEmpty()) m.put("fieldErrors", fields);
        return ResponseEntity.badRequest().body(m);
    }

    /** Guest accounts can shop but not post ratings or reviews. */
    private static ResponseEntity<Map<String, Object>> guestBlocked() {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            Map.of("error", "Please sign in or create an account to rate and review vehicles."));
    }

    private static final String OWNERS_ONLY =
        "Only verified owners can rate or review a vehicle. Buy this vehicle with your account first.";

    /** Null when the user may rate/review this vehicle; otherwise the 403 to return. */
    private ResponseEntity<Map<String, Object>> gate(User u, Long vehicleId) {
        if (GuestAccounts.isGuest(u)) return guestBlocked();
        if (!isOwner(u.getId(), vehicleId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", OWNERS_ONLY, "code", "OWNERS_ONLY"));
        }
        return null;
    }

    private boolean isOwner(Long userId, Long vehicleId) {
        return orderItems.existsByOrderUserIdAndVehicleId(userId, vehicleId);
    }

    // ---------------- read ----------------

    @GetMapping("/api/vehicles/{vehicleId}/reviews")
    @Transactional(readOnly = true)
    public Map<String, Object> list(@PathVariable Long vehicleId, @RequestParam(required = false) Long userId) {
        vehicle(vehicleId);
        List<Review> all = reviews.findByVehicleIdOrderByUpdatedAtDescIdDesc(vehicleId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("summary", summary(all));
        out.put("reviews", all.stream().filter(Review::hasWrittenReview).map(this::toDto).toList());
        Review mine = userId == null ? null
            : all.stream().filter(r -> r.getUser().getId().equals(userId)).findFirst().orElse(null);
        out.put("myReview", mine == null ? null : toDto(mine));
        boolean owner = userId != null
            && users.findById(userId).map(u -> !GuestAccounts.isGuest(u)).orElse(false)
            && isOwner(userId, vehicleId);
        out.put("canReview", owner);
        return out;
    }

    @GetMapping("/api/ratings/summary")
    @Transactional(readOnly = true)
    public Map<Long, Map<String, Object>> allSummaries() {
        Map<Long, List<Review>> byVehicle = reviews.findAll().stream()
            .collect(Collectors.groupingBy(r -> r.getVehicle().getId()));
        Map<Long, Map<String, Object>> out = new LinkedHashMap<>();
        byVehicle.forEach((id, list) -> {
            Map<String, Object> s = new LinkedHashMap<>();
            s.put("average", average(list));
            s.put("count", list.size());
            out.put(id, s);
        });
        return out;
    }

    // ---------------- write ----------------

    /** PB25: quick star rating. Keeps any written review the user already has. */
    @PutMapping("/api/vehicles/{vehicleId}/rating")
    @Transactional
    public ResponseEntity<?> rate(@PathVariable Long vehicleId, @RequestParam Long userId,
                                  @RequestBody(required = false) RatingRequest body) {
        User u = user(userId);
        Vehicle v = vehicle(vehicleId);
        ResponseEntity<Map<String, Object>> blocked = gate(u, vehicleId);
        if (blocked != null) return blocked;
        Integer rating = body == null ? null : body.rating();
        if (rating == null || rating < 1 || rating > 5) {
            return bad("Rating must be a whole number from 1 to 5.", Map.of("rating", "Choose 1 to 5 stars."));
        }
        Review r = reviews.findByUserIdAndVehicleId(userId, vehicleId).orElseGet(() -> {
            Review n = new Review();
            n.setUser(u);
            n.setVehicle(v);
            return n;
        });
        r.setRating(rating);
        reviews.save(r);
        return ResponseEntity.ok(toDto(r));
    }

    /** PB24: structured review (rating + title + comment + optional pros/cons/recommend). */
    @PutMapping("/api/vehicles/{vehicleId}/review")
    @Transactional
    public ResponseEntity<?> write(@PathVariable Long vehicleId, @RequestParam Long userId,
                                   @RequestBody(required = false) ReviewRequest body) {
        User u = user(userId);
        Vehicle v = vehicle(vehicleId);
        ResponseEntity<Map<String, Object>> blocked = gate(u, vehicleId);
        if (blocked != null) return blocked;
        if (body == null) return bad("A review is required.", null);

        Map<String, String> errors = new LinkedHashMap<>();
        if (body.rating() == null || body.rating() < 1 || body.rating() > 5)
            errors.put("rating", "Choose 1 to 5 stars.");

        requireScore(errors, "winterRange", body.winterRange(), "Rate the real-world winter range.");
        requireScore(errors, "homeCharging", body.homeCharging(), "Rate your home charging experience.");
        requireScore(errors, "softwareUpdates", body.softwareUpdates(), "Rate the software updates.");
        requireScore(errors, "satisfaction", body.satisfaction(), "Rate your overall satisfaction.");

        String title = clean(body.title());
        if (title.length() < TITLE_MIN || title.length() > TITLE_MAX)
            errors.put("title", "Title must be " + TITLE_MIN + " to " + TITLE_MAX + " characters.");

        String comment = clean(body.comment());
        if (comment.length() < COMMENT_MIN || comment.length() > COMMENT_MAX)
            errors.put("comment", "Review must be " + COMMENT_MIN + " to " + COMMENT_MAX + " characters.");

        String pros = clean(body.pros());
        if (pros.length() > LIST_MAX) errors.put("pros", "Pros must be at most " + LIST_MAX + " characters.");
        String cons = clean(body.cons());
        if (cons.length() > LIST_MAX) errors.put("cons", "Cons must be at most " + LIST_MAX + " characters.");

        if (!errors.isEmpty()) return bad("Please correct the highlighted fields.", errors);

        Review r = reviews.findByUserIdAndVehicleId(userId, vehicleId).orElseGet(() -> {
            Review n = new Review();
            n.setUser(u);
            n.setVehicle(v);
            return n;
        });
        r.setRating(body.rating());
        r.setWinterRangeRating(body.winterRange());
        r.setHomeChargingRating(body.homeCharging());
        r.setSoftwareUpdatesRating(body.softwareUpdates());
        r.setSatisfactionRating(body.satisfaction());
        r.setTitle(title);
        r.setComment(comment);
        r.setPros(pros.isEmpty() ? null : pros);
        r.setCons(cons.isEmpty() ? null : cons);
        r.setWouldRecommend(body.wouldRecommend());
        reviews.save(r);
        return ResponseEntity.ok(toDto(r));
    }

    @DeleteMapping("/api/vehicles/{vehicleId}/review")
    @Transactional
    public ResponseEntity<?> delete(@PathVariable Long vehicleId, @RequestParam Long userId) {
        if (GuestAccounts.isGuest(user(userId))) return guestBlocked();
        vehicle(vehicleId);
        Review r = reviews.findByUserIdAndVehicleId(userId, vehicleId).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "You have not reviewed this vehicle"));
        reviews.delete(r);
        return ResponseEntity.ok(Map.of("message", "Your rating and review were removed."));
    }

    // ---------------- helpers ----------------

    private static void requireScore(Map<String, String> errors, String field, Integer v, String message) {
        if (v == null || v < 1 || v > 5) errors.put(field, message);
    }

    /** Trims, collapses whitespace runs but keeps line breaks, null becomes "". */
    private static String clean(String s) {
        if (s == null) return "";
        return s.replace("\r", "").replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
    }

    private static double average(List<Review> list) {
        return Math.round(list.stream().mapToInt(Review::getRating).average().orElse(0) * 10.0) / 10.0;
    }

    private static Map<String, Object> summary(List<Review> list) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("average", average(list));
        s.put("count", list.size());
        Map<Integer, Long> counts = list.stream().collect(Collectors.groupingBy(Review::getRating, Collectors.counting()));
        Map<String, Long> dist = new LinkedHashMap<>();
        for (int i = 5; i >= 1; i--) dist.put(String.valueOf(i), counts.getOrDefault(i, 0L));
        s.put("distribution", dist);
        long recYes = list.stream().filter(r -> Boolean.TRUE.equals(r.getWouldRecommend())).count();
        long recAny = list.stream().filter(r -> r.getWouldRecommend() != null).count();
        s.put("recommendPercent", recAny == 0 ? null : Math.round(100.0 * recYes / recAny));
        s.put("winterRangeAverage", avgOf(list, Review::getWinterRangeRating));
        s.put("homeChargingAverage", avgOf(list, Review::getHomeChargingRating));
        s.put("softwareUpdatesAverage", avgOf(list, Review::getSoftwareUpdatesRating));
        s.put("satisfactionAverage", avgOf(list, Review::getSatisfactionRating));
        return s;
    }

    /** Average of a category over the reviews that have it, or null when none do. */
    private static Double avgOf(List<Review> list, java.util.function.Function<Review, Integer> f) {
        OptionalDouble d = list.stream().map(f).filter(Objects::nonNull).mapToInt(Integer::intValue).average();
        return d.isPresent() ? Math.round(d.getAsDouble() * 10.0) / 10.0 : null;
    }

    private Map<String, Object> toDto(Review r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("userId", r.getUser().getId());
        m.put("author", displayName(r.getUser().getName()));
        m.put("rating", r.getRating());
        m.put("title", r.getTitle());
        m.put("comment", r.getComment());
        m.put("pros", r.getPros());
        m.put("cons", r.getCons());
        m.put("wouldRecommend", r.getWouldRecommend());
        m.put("winterRange", r.getWinterRangeRating());
        m.put("homeCharging", r.getHomeChargingRating());
        m.put("softwareUpdates", r.getSoftwareUpdatesRating());
        m.put("satisfaction", r.getSatisfactionRating());
        m.put("verifiedPurchase", orderItems.existsByOrderUserIdAndVehicleId(
            r.getUser().getId(), r.getVehicle().getId()));
        m.put("createdAt", r.getCreatedAt() == null ? null : r.getCreatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        m.put("updatedAt", r.getUpdatedAt() == null ? null : r.getUpdatedAt().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
        return m;
    }

    /** "Jane Doe" becomes "Jane D." so full names are not published. */
    static String displayName(String name) {
        String[] parts = name == null ? new String[0] : name.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) return "Customer";
        if (parts.length == 1) return parts[0];
        return parts[0] + " " + parts[parts.length - 1].charAt(0) + ".";
    }
}
