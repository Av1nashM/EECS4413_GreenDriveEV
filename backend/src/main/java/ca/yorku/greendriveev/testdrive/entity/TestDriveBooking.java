package ca.yorku.greendriveev.testdrive.entity;

import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.testdrive.dto.TestDriveType;
import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(
        name = "test_drive_bookings",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_test_drive_vehicle_start",
                columnNames = {"vehicle_id", "starts_at"}
        )
)
public class TestDriveBooking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @Enumerated(EnumType.STRING)
    @Column(name = "drive_type", nullable = false, length = 20)
    private TestDriveType type;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(length = 300)
    private String address;

    protected TestDriveBooking() {}

    public TestDriveBooking(
            User customer,
            Vehicle vehicle,
            TestDriveType type,
            Instant startsAt,
            String address
    ) {
        this.customer = customer;
        this.vehicle = vehicle;
        reschedule(type, startsAt, address);
    }

    public void reschedule(TestDriveType type, Instant startsAt, String address) {
        this.type = type;
        this.startsAt = startsAt;
        this.address = address == null || address.isBlank() ? null : address.strip();
    }

    public Long getId() {
        return id;
    }

    public User getCustomer() {
        return customer;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public TestDriveType getType() {
        return type;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public String getAddress() {
        return address;
    }
}
