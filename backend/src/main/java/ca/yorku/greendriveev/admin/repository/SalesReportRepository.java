package ca.yorku.greendriveev.admin.repository;

import ca.yorku.greendriveev.model.OrderItem;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

/** Read-only queries over the existing orders and order_items tables. */
public interface SalesReportRepository extends Repository<OrderItem, Long> {

    interface VehicleSales {
        Long getVehicleId();
        String getName();
        Long getQuantity();
        Double getRevenue();
    }

    @Query("""
            select i.vehicle.id as vehicleId, i.vehicleName as name,
                   sum(i.quantity) as quantity, sum(i.lineTotal) as revenue
            from OrderItem i
            where i.order.status = 'PAID' and i.order.createdAt >= :from and i.order.createdAt < :to
            group by i.vehicle.id, i.vehicleName
            order by sum(i.lineTotal) desc, i.vehicleName
            """)
    List<VehicleSales> salesByVehicle(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select count(distinct i.order.id)
            from OrderItem i
            where i.order.status = 'PAID' and i.order.createdAt >= :from and i.order.createdAt < :to
            """)
    long countOrders(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
