package ca.yorku.greendriveev.recommendation.dto;

import ca.yorku.greendriveev.catalog.dto.VehicleSummaryDTO;

public record VehicleMatchDTO(
        VehicleSummaryDTO vehicle,
        int referenceRangeKm,
        long distanceBetweenChargesKm
) {}