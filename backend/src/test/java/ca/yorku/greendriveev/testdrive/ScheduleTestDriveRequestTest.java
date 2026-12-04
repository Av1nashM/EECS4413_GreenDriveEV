package ca.yorku.greendriveev.testdrive;

import ca.yorku.greendriveev.testdrive.dto.ScheduleTestDriveRequest;
import ca.yorku.greendriveev.testdrive.dto.TestDriveType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleTestDriveRequestTest {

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
    void atHomeDriveRequiresAnAddress() {
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);

        var valid = new ScheduleTestDriveRequest(
                1L, TestDriveType.AT_HOME, tomorrow, "10 Example Street, Toronto"
        );
        var missingAddress = new ScheduleTestDriveRequest(
                1L, TestDriveType.AT_HOME, tomorrow, "  "
        );

        assertTrue(validator.validate(valid).isEmpty());
        assertFalse(validator.validate(missingAddress).isEmpty());
    }

    @Test
    void virtualDriveAcceptsAnOmittedAddress() {
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);

        var valid = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, tomorrow, null
        );
        var withAddress = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, tomorrow, "10 Example Street, Toronto"
        );

        assertTrue(validator.validate(valid).isEmpty());
        assertFalse(validator.validate(withAddress).isEmpty());
    }

    @Test
    void rejectsAPastStartTime() {
        var request = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, Instant.now().minus(1, ChronoUnit.DAYS), null
        );

        assertFalse(validator.validate(request).isEmpty());
    }
}