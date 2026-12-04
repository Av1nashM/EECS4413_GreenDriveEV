package ca.yorku.greendriveev.appraisal.service;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class AppraisalCalculator {

    private static final String RULES_VERSION = "v1";
    private static final BigDecimal KM_PER_PERCENT = BigDecimal.valueOf(10_000);
    private static final BigDecimal MAX_MILEAGE_PERCENT = BigDecimal.TEN;

    public AppraisalCalculation calculate(
            VehicleAppraisalRequest request,
            AppraisalPriceReference reference
    ) {
        BigDecimal mileageDifference = reference.medianMileageKm()
                .subtract(BigDecimal.valueOf(request.mileageKm()));

        BigDecimal mileagePercent = mileageDifference
                .divide(KM_PER_PERCENT)
                .max(MAX_MILEAGE_PERCENT.negate())
                .min(MAX_MILEAGE_PERCENT);

        int conditionPercent = switch (request.condition()) {
            case EXCELLENT -> 5;
            case GOOD -> 0;
            case FAIR -> -5;
            case POOR -> -15;
        };

        int accidentPercent = switch (request.accidentStatus()) {
            case NO_REPORTED_ACCIDENTS, UNKNOWN -> 0;
            case ACCIDENT_REPORTED -> -10;
        };

        BigDecimal totalPercent = mileagePercent
                .add(BigDecimal.valueOf(conditionPercent))
                .add(BigDecimal.valueOf(accidentPercent));

        BigDecimal multiplier = BigDecimal.ONE.add(totalPercent.movePointLeft(2));
        BigDecimal estimatedValue = reference.medianAskingPriceCad()
                .multiply(multiplier)
                .setScale(2, RoundingMode.HALF_UP);

        return new AppraisalCalculation(
                RULES_VERSION,
                reference,
                mileagePercent,
                conditionPercent,
                accidentPercent,
                estimatedValue
        );
    }
}