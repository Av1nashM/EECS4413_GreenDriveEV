package ca.yorku.greendriveev.appraisal.dto;

import ca.yorku.greendriveev.appraisal.entity.Appraisal;
import ca.yorku.greendriveev.appraisal.service.AppraisalCalculation;

import java.time.Instant;

public record AppraisalResponse(
        Long appraisalId,
        Instant createdAt,
        VehicleAppraisalRequest vehicle,
        AppraisalCalculation calculation
) {
    public static AppraisalResponse from(Appraisal appraisal) {
        return new AppraisalResponse(
                appraisal.getId(),
                appraisal.getCreatedAt(),
                appraisal.submittedVehicle(),
                appraisal.savedCalculation()
        );
    }
}