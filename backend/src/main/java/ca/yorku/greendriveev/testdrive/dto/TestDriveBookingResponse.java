package ca.yorku.greendriveev.testdrive.dto;

import java.time.Instant;

public record TestDriveBookingResponse(
        Long bookingId,
        Long vehicleId,
        TestDriveType type,
        Instant startsAt,
        String address
) {}