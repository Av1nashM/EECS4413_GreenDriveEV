package ca.yorku.greendriveev.testdrive.service;

import ca.yorku.greendriveev.catalog.exception.VehicleNotFoundException;
import ca.yorku.greendriveev.identity.exception.InvalidCredentialsException;
import ca.yorku.greendriveev.repository.UserRepository;
import ca.yorku.greendriveev.repository.VehicleRepository;
import ca.yorku.greendriveev.testdrive.dto.ScheduleTestDriveRequest;
import ca.yorku.greendriveev.testdrive.dto.TestDriveBookingResponse;
import ca.yorku.greendriveev.testdrive.entity.TestDriveBooking;
import ca.yorku.greendriveev.testdrive.exception.TestDriveSlotTakenException;
import ca.yorku.greendriveev.testdrive.repository.TestDriveBookingRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.Locale;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TestDriveBookingServiceImpl implements TestDriveBookingService {

    private final TestDriveBookingRepository bookings;
    private final UserRepository users;
    private final VehicleRepository vehicles;

    public TestDriveBookingServiceImpl(
            TestDriveBookingRepository bookings,
            UserRepository users,
            VehicleRepository vehicles
    ) {
        this.bookings = bookings;
        this.users = users;
        this.vehicles = vehicles;
    }

    @Override
    @Transactional
    public TestDriveBookingResponse schedule(
            Long customerId, ScheduleTestDriveRequest request
    ) {
        var customer = users.findById(customerId)
                .orElseThrow(InvalidCredentialsException::new);
        var vehicle = vehicles.findById(request.vehicleId())
                .orElseThrow(() -> new VehicleNotFoundException(request.vehicleId()));

        var booking = new TestDriveBooking(
                customer, vehicle, request.type(), request.startsAt(), request.address()
        );

        return saveBooking(booking);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestDriveBookingResponse> list(Long customerId, Long vehicleId) {
        return bookings.findByCustomer_IdAndVehicle_IdOrderByStartsAtAsc(customerId, vehicleId)
                .stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public TestDriveBookingResponse edit(Long customerId, Long bookingId, ScheduleTestDriveRequest request) {
        var booking = ownedBooking(customerId, bookingId);
        if (!booking.getVehicle().getId().equals(request.vehicleId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The booking belongs to a different vehicle.");
        }
        booking.reschedule(request.type(), request.startsAt(), request.address());
        return saveBooking(booking);
    }

    @Override
    @Transactional
    public void cancel(Long customerId, Long bookingId) {
        bookings.delete(ownedBooking(customerId, bookingId));
    }

    private TestDriveBooking ownedBooking(Long customerId, Long bookingId) {
        return bookings.findByIdAndCustomer_Id(bookingId, customerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
    }

    private TestDriveBookingResponse saveBooking(TestDriveBooking booking) {
        try {
            bookings.saveAndFlush(booking);
        } catch (DataIntegrityViolationException ex) {
            if (isSlotConflict(ex)) {
                throw new TestDriveSlotTakenException(ex);
            }
            throw ex;
        }

        return toResponse(booking);
    }

    private TestDriveBookingResponse toResponse(TestDriveBooking booking) {
        return new TestDriveBookingResponse(
                booking.getId(),
                booking.getVehicle().getId(),
                booking.getType(),
                booking.getStartsAt(),
                booking.getAddress()
        );
    }

    private boolean isSlotConflict(DataIntegrityViolationException ex) {
        if (!(ex.getMostSpecificCause() instanceof SQLException sql)) {
            return false;
        }

        String message = sql.getMessage();
        return "23505".equals(sql.getSQLState())
                && message != null
                && message.toLowerCase(Locale.ROOT).contains("uk_test_drive_vehicle_start");
    }
}
