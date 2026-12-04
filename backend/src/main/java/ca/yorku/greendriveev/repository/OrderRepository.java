package ca.yorku.greendriveev.repository;

import ca.yorku.greendriveev.model.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
