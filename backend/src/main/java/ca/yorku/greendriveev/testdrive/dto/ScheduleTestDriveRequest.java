package ca.yorku.greendriveev.testdrive.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record ScheduleTestDriveRequest(
        @NotNull @Positive Long vehicleId,
        @NotNull TestDriveType type,
        @NotNull @Future Instant startsAt,
        @Size(max = 300) String address
) {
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