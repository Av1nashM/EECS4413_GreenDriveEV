package ca.yorku.greendriveev.testdrive.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public record ScheduleTestDriveRequest(
        @NotNull @Positive Long vehicleId,
        @NotNull TestDriveType type,
        @NotNull @Future Instant startsAt,
        @Size(max = 300) String address,
        @NotNull @Pattern(regexp = "G2|G", message = "A G2 or G licence is required.") String licenceClass,
        @NotNull LocalDate licenceExpiry
) {
    private static final ZoneId BOOKING_ZONE = ZoneId.of("America/Toronto");

    @JsonIgnore
    @AssertTrue(message = "Your licence must be valid on the test drive date.")
    public boolean isLicenceValidOnDriveDate() {
        return startsAt == null || licenceExpiry == null
                || !licenceExpiry.isBefore(startsAt.atZone(BOOKING_ZONE).toLocalDate());
    }

    @JsonIgnore
    @AssertTrue(message = "Enter an address for an at-home test drive and leave it empty for a virtual drive.")
    public boolean isAddressValidForType() {
        if (type == null) {
            return true; 
        }

        boolean hasAddress = address != null && !address.isBlank();
        return switch (type) {
            case AT_HOME -> hasAddress;
            case VIRTUAL -> !hasAddress;
        };
    }
}
