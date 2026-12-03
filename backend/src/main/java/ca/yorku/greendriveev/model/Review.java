package ca.yorku.greendriveev.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * PB24 / PB25: a user's rating (1-5) of a vehicle, optionally with a structured written review
 * (title, comment, pros, cons, recommend). A user has at most one row per vehicle.
 */
@Entity
@Table(name = "reviews", uniqueConstraints = {
    @UniqueConstraint(name = "uk_reviews_user_vehicle", columnNames = {"user_id", "vehicle_id"})
})
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false,
        foreignKey = @ForeignKey(name = "fk_reviews_user"))
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false,
        foreignKey = @ForeignKey(name = "fk_reviews_vehicle"))
    private Vehicle vehicle;

    @Column(nullable = false)
    private int rating;

    @Column(length = 120)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(length = 500)
    private String pros;

    @Column(length = 500)
    private String cons;

    // Verified-owner ratings, 1-5 each. Nullable so ratings saved before these existed still load.
    @Column(name = "winter_range_rating") private Integer winterRangeRating;
    @Column(name = "home_charging_rating") private Integer homeChargingRating;
    @Column(name = "software_updates_rating") private Integer softwareUpdatesRating;
    @Column(name = "satisfaction_rating") private Integer satisfactionRating;

    @Column(name = "would_recommend")
    private Boolean wouldRecommend;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() { updatedAt = LocalDateTime.now(); }

    public Review() {}

    /** True when the user wrote more than just a star rating. */
    public boolean hasWrittenReview() {
        return (title != null && !title.isBlank()) || (comment != null && !comment.isBlank());
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public Vehicle getVehicle() { return vehicle; }
    public void setVehicle(Vehicle vehicle) { this.vehicle = vehicle; }
    public int getRating() { return rating; }
    public void setRating(int rating) { this.rating = rating; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public String getPros() { return pros; }
    public void setPros(String pros) { this.pros = pros; }
    public String getCons() { return cons; }
    public void setCons(String cons) { this.cons = cons; }
    public Integer getWinterRangeRating() { return winterRangeRating; }
    public void setWinterRangeRating(Integer v) { this.winterRangeRating = v; }
    public Integer getHomeChargingRating() { return homeChargingRating; }
    public void setHomeChargingRating(Integer v) { this.homeChargingRating = v; }
    public Integer getSoftwareUpdatesRating() { return softwareUpdatesRating; }
    public void setSoftwareUpdatesRating(Integer v) { this.softwareUpdatesRating = v; }
    public Integer getSatisfactionRating() { return satisfactionRating; }
    public void setSatisfactionRating(Integer v) { this.satisfactionRating = v; }
    public Boolean getWouldRecommend() { return wouldRecommend; }
    public void setWouldRecommend(Boolean wouldRecommend) { this.wouldRecommend = wouldRecommend; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
