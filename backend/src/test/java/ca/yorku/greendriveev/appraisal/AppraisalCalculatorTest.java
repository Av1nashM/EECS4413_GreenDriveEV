package ca.yorku.greendriveev.appraisal;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.dto.VehicleCondition;
import ca.yorku.greendriveev.appraisal.service.AppraisalCalculator;
import ca.yorku.greendriveev.appraisal.service.AppraisalPriceReference;
import ca.yorku.greendriveev.model.AccidentStatus;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppraisalCalculatorTest {

    private final AppraisalCalculator calculator = new AppraisalCalculator();

    @ParameterizedTest
    @CsvSource({
            // Reference km, customer km, condition, history, mileage %, condition %, accident %, CAD
            "50000,   50000,  GOOD,      NO_REPORTED_ACCIDENTS,  0,       0,   0, 19500.00",
            "50000,   70000,  FAIR,      ACCIDENT_REPORTED,     -2,      -5, -10, 16185.00",
            "150000,  10000,  EXCELLENT, UNKNOWN,               10,       5,   0, 22425.00",
            "50000,   200000, POOR,      UNKNOWN,              -10,     -15,   0, 14625.00",
            "50000.5, 50000,  GOOD,      NO_REPORTED_ACCIDENTS,  0.00005, 0,   0, 19500.01"
    })
    void calculatesEstimateAndExplainsEachAdjustment(
            BigDecimal referenceKm,
            int customerKm,
            VehicleCondition condition,
            AccidentStatus accidentStatus,
            BigDecimal expectedMileagePercent,
            int expectedConditionPercent,
            int expectedAccidentPercent,
            BigDecimal expectedValue
    ) {
        var reference = new AppraisalPriceReference(
                2, new BigDecimal("19500.00"), referenceKm
        );
        var request = new VehicleAppraisalRequest(
                "Nissan", "Leaf", 2019, customerKm, condition, accidentStatus
        );

        var result = calculator.calculate(request, reference);

        assertEquals("v1", result.rulesVersion());
        assertEquals(reference, result.reference());
        assertEquals(0, expectedMileagePercent.compareTo(result.mileageAdjustmentPercent()));
        assertEquals(expectedConditionPercent, result.conditionAdjustmentPercent());
        assertEquals(expectedAccidentPercent, result.accidentAdjustmentPercent());
        assertEquals(expectedValue, result.estimatedValueCad());
    }
}