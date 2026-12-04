package ca.yorku.greendriveev.analytics.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/** One tracked action on the site. visitorKey is a keyed hash: no IP address is stored. */
@Entity
@Table(name = "site_events", indexes = @Index(name = "idx_site_events_created", columnList = "created_at"))
public class SiteEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private EventType type;

    @Column(length = 200)
    private String path;

    // Plain ids, no foreign keys: tracking must never block deleting a vehicle or user.
    @Column(name = "vehicle_id")
    private Long vehicleId;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "visitor_key", nullable = false, length = 64)
    private String visitorKey;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected SiteEvent() {}

    public SiteEvent(EventType type, String path, Long vehicleId, Long userId,
                     String visitorKey, LocalDateTime createdAt) {
        this.type = type;
        this.path = path;
        this.vehicleId = vehicleId;
        this.userId = userId;
        this.visitorKey = visitorKey;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public EventType getType() { return type; }
    public String getPath() { return path; }
    public Long getVehicleId() { return vehicleId; }
    public Long getUserId() { return userId; }
    public String getVisitorKey() { return visitorKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
