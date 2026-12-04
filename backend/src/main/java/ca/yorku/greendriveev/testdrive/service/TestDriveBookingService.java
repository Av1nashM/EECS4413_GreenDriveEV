package ca.yorku.greendriveev.testdrive.service;

import ca.yorku.greendriveev.testdrive.dto.ScheduleTestDriveRequest;
import ca.yorku.greendriveev.testdrive.dto.TestDriveBookingResponse;

public interface TestDriveBookingService {
    TestDriveBookingResponse schedule(Long customerId, ScheduleTestDriveRequest request);
}