package ca.yorku.greendriveev.testdrive;

import ca.yorku.greendriveev.model.User;
import ca.yorku.greendriveev.model.Vehicle;
import ca.yorku.greendriveev.repository.UserRepository;
import ca.yorku.greendriveev.repository.VehicleRepository;
import ca.yorku.greendriveev.testdrive.dto.TestDriveType;
import ca.yorku.greendriveev.testdrive.entity.TestDriveBooking;
import ca.yorku.greendriveev.testdrive.repository.TestDriveBookingRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class TestDriveBookingRepositoryTest {

    private static final Instant START = Instant.parse("2030-06-15T14:00:00Z");

    @Autowired TestDriveBookingRepository bookings;
    @Autowired UserRepository users;
    @Autowired VehicleRepository vehicles;
    @Autowired EntityManager entityManager;

    private Vehicle vehicle;
    private User customer;

    @BeforeEach
    void setUp() {
        vehicle = vehicles.saveAndFlush(new Vehicle(
                "Nissan", "Leaf", 2019, 20000, 50000,
                "Hatchback", "Test history", null
        ));
        customer = saveCustomer("driver-one@example.com");
    }

    @Test
    void savesAndReloadsAnAtHomeBooking() {
        var booking = bookings.saveAndFlush(new TestDriveBooking(
                customer, vehicle, TestDriveType.AT_HOME, START,
                "10 Example Street, Toronto"
        ));
        Long bookingId = booking.getId();
        entityManager.clear();

        var stored = bookings.findById(bookingId).orElseThrow();

        assertEquals(customer.getId(), stored.getCustomer().getId());
        assertEquals(vehicle.getId(), stored.getVehicle().getId());
        assertEquals(TestDriveType.AT_HOME, stored.getType());
        assertEquals(START, stored.getStartsAt());
        assertEquals("10 Example Street, Toronto", stored.getAddress());
    }

    @Test
    void rejectsASecondCustomerBookingTheSameVehicleAndStartTime() {
        User secondCustomer = saveCustomer("driver-two@example.com");

        bookings.saveAndFlush(new TestDriveBooking(
                customer, vehicle, TestDriveType.VIRTUAL, START, null
        ));

        var conflictingBooking = new TestDriveBooking(
                secondCustomer, vehicle, TestDriveType.AT_HOME, START,
                "20 Example Street, Toronto"
        );

        assertThrows(DataIntegrityViolationException.class,
                () -> bookings.saveAndFlush(conflictingBooking));
    }

    private User saveCustomer(String email) {
        var user = new User();
        user.setName("Test Driver");
        user.setEmail(email);
        user.setPasswordHash("unused-in-repository-test");
        return users.saveAndFlush(user);
    }
}