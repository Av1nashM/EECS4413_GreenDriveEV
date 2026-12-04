package ca.yorku.greendriveev.appraisal;

import ca.yorku.greendriveev.appraisal.dto.VehicleAppraisalRequest;
import ca.yorku.greendriveev.appraisal.dto.VehicleCondition;
import ca.yorku.greendriveev.model.AccidentStatus;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleAppraisalRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void acceptsZeroMileageAndExplicitlyUnknownAccidentHistory() {
        var request = new VehicleAppraisalRequest(
                " Nissan ", " Leaf ", 2019, 0,
                VehicleCondition.GOOD, AccidentStatus.UNKNOWN
        );

        assertTrue(validator.validate(request).isEmpty());
        assertEquals("Nissan", request.make());
        assertEquals("Leaf", request.model());
    }

    @Test
    void identifiesInvalidFieldsBeforeValuation() {
        var request = new VehicleAppraisalRequest(
                "  ", null, 0, -1, null, null
        );

        var invalidFields = validator.validate(request).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(
                Set.of("make", "model", "year", "mileageKm", "condition", "accidentStatus"),
                invalidFields
        );
    }
}