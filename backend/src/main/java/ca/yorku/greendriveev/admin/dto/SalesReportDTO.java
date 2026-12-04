package ca.yorku.greendriveev.admin.dto;

import java.math.BigDecimal;
import java.util.List;

/** One month of paid orders. Revenue is before tax and includes customization costs. */
public record SalesReportDTO(
        int year,
        int month,
        long orderCount,
        long vehiclesSold,
        BigDecimal revenue,
        List<VehicleSalesDTO> vehicles) {
}
