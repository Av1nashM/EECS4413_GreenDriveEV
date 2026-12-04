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
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleTestDriveRequestTest {
    private static final LocalDate EXPIRY = LocalDate.now().plusYears(1);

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
                1L, TestDriveType.AT_HOME, tomorrow, "10 Example Street, Toronto", "G", EXPIRY
        );
        var missingAddress = new ScheduleTestDriveRequest(
                1L, TestDriveType.AT_HOME, tomorrow, "  ", "G", EXPIRY
        );

        assertTrue(validator.validate(valid).isEmpty());
        assertFalse(validator.validate(missingAddress).isEmpty());
    }

    @Test
    void virtualDriveAcceptsAnOmittedAddress() {
        Instant tomorrow = Instant.now().plus(1, ChronoUnit.DAYS);

        var valid = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, tomorrow, null, "G2", EXPIRY
        );
        var withAddress = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, tomorrow, "10 Example Street, Toronto", "G2", EXPIRY
        );

        assertTrue(validator.validate(valid).isEmpty());
        assertFalse(validator.validate(withAddress).isEmpty());
    }

    @Test
    void rejectsAPastStartTime() {
        var request = new ScheduleTestDriveRequest(
                1L, TestDriveType.VIRTUAL, Instant.now().minus(1, ChronoUnit.DAYS), null, "G", EXPIRY
        );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void requiresAnEligibleClassAndCoverageThroughTheTorontoAppointmentDate() {
        ZoneId toronto = ZoneId.of("America/Toronto");
        LocalDate day = LocalDate.now(toronto).plusDays(5);
        Instant start = day.atTime(23, 30).atZone(toronto).toInstant();
        for (String licence : new String[] {"G", "G2"}) {
            assertTrue(validator.validate(new ScheduleTestDriveRequest(
                    1L, TestDriveType.VIRTUAL, start, null, licence, day)).isEmpty());
        }
        for (String licence : new String[] {"G1", "", null}) {
            assertFalse(validator.validate(new ScheduleTestDriveRequest(
                    1L, TestDriveType.VIRTUAL, start, null, licence, day)).isEmpty());
        }
        for (LocalDate expiry : new LocalDate[] {day.minusDays(1), null}) {
            assertFalse(validator.validate(new ScheduleTestDriveRequest(
                    1L, TestDriveType.VIRTUAL, start, null, "G2", expiry)).isEmpty());
        }
    }
}
