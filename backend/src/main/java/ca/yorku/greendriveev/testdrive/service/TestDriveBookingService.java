package ca.yorku.greendriveev.testdrive.service;

import ca.yorku.greendriveev.testdrive.dto.ScheduleTestDriveRequest;
import ca.yorku.greendriveev.testdrive.dto.TestDriveBookingResponse;
import java.util.List;

public interface TestDriveBookingService {
    TestDriveBookingResponse schedule(Long customerId, ScheduleTestDriveRequest request);
    List<TestDriveBookingResponse> list(Long customerId, Long vehicleId);
    TestDriveBookingResponse edit(Long customerId, Long bookingId, ScheduleTestDriveRequest request);
    void cancel(Long customerId, Long bookingId);
}
