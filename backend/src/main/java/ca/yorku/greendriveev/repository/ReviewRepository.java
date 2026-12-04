package ca.yorku.greendriveev.repository;

import ca.yorku.greendriveev.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByVehicleIdOrderByUpdatedAtDescIdDesc(Long vehicleId);
    Optional<Review> findByUserIdAndVehicleId(Long userId, Long vehicleId);
}
