package ca.yorku.greendriveev.testdrive.repository;

import ca.yorku.greendriveev.testdrive.entity.TestDriveBooking;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestDriveBookingRepository
        extends JpaRepository<TestDriveBooking, Long> {
}