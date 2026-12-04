package ca.yorku.greendriveev.appraisal.dto;

import ca.yorku.greendriveev.model.AccidentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record VehicleAppraisalRequest(
        @NotBlank @Size(max = 100) String make,
        @NotBlank @Size(max = 100) String model,
        @NotNull @Min(1) @Max(9999) Integer year,
        @NotNull @PositiveOrZero Integer mileageKm,
        @NotNull VehicleCondition condition,
        @NotNull AccidentStatus accidentStatus
) {
    public VehicleAppraisalRequest {
        if (make != null) make = make.strip();
        if (model != null) model = model.strip();
    }
}