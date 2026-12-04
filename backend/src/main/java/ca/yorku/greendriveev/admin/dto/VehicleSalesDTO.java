package ca.yorku.greendriveev.admin.dto;

import java.math.BigDecimal;

public record VehicleSalesDTO(Long vehicleId, String name, long quantity, BigDecimal revenue) {
}
