package ca.yorku.greendriveev.repository;

import ca.yorku.greendriveev.model.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    boolean existsByOrderUserIdAndVehicleId(Long userId, Long vehicleId);
}
