package ca.yorku.greendriveev.testdrive.repository;

import ca.yorku.greendriveev.testdrive.entity.TestDriveBooking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface TestDriveBookingRepository
        extends JpaRepository<TestDriveBooking, Long> {
    List<TestDriveBooking> findByCustomer_IdAndVehicle_IdOrderByStartsAtAsc(
            Long customerId, Long vehicleId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<TestDriveBooking> findByIdAndCustomer_Id(Long id, Long customerId);
}
