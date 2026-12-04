package ca.yorku.greendriveev.testdrive.controller;

import ca.yorku.greendriveev.identity.service.TokenClaims;
import ca.yorku.greendriveev.testdrive.dto.ScheduleTestDriveRequest;
import ca.yorku.greendriveev.testdrive.dto.TestDriveBookingResponse;
import ca.yorku.greendriveev.testdrive.service.TestDriveBookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/test-drives")
@CrossOrigin(origins = "${app.cors.allowed-origins}")
public class TestDriveBookingController {

    private final TestDriveBookingService bookings;

    public TestDriveBookingController(TestDriveBookingService bookings) {
        this.bookings = bookings;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TestDriveBookingResponse schedule(
            @AuthenticationPrincipal TokenClaims customer,
            @Valid @RequestBody ScheduleTestDriveRequest request
    ) {
        return bookings.schedule(customer.userId(), request);
    }

    @GetMapping
    public List<TestDriveBookingResponse> list(
            @AuthenticationPrincipal TokenClaims customer, @RequestParam Long vehicleId) {
        return bookings.list(customer.userId(), vehicleId);
    }

    @PutMapping("/{bookingId}")
    public TestDriveBookingResponse edit(
            @AuthenticationPrincipal TokenClaims customer, @PathVariable Long bookingId,
            @Valid @RequestBody ScheduleTestDriveRequest request) {
        return bookings.edit(customer.userId(), bookingId, request);
    }

    @DeleteMapping("/{bookingId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(@AuthenticationPrincipal TokenClaims customer, @PathVariable Long bookingId) {
        bookings.cancel(customer.userId(), bookingId);
    }
}
