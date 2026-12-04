package ca.yorku.greendriveev.testdrive.exception;

public class TestDriveSlotTakenException extends RuntimeException {

    public TestDriveSlotTakenException(Throwable cause) {
        super("This vehicle is already booked for that start time.", cause);
    }
}