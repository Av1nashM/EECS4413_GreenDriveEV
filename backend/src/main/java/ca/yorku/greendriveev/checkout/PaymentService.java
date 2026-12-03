package ca.yorku.greendriveev.checkout;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simulated payment gateway (UC P4). There is no real payment provider: the first two
 * authorization requests are approved and every third one is denied, then the pattern repeats
 * (approve, approve, deny, approve, approve, deny, ...). The counter is shared by all users and
 * only counts requests whose card and shipping data already passed validation.
 */
@Service
public class PaymentService {

    public static final String APPROVED_MESSAGE = "Order Successfully Completed.";
    public static final String DENIED_MESSAGE = "Credit Card Authorization Failed.";

    private final AtomicInteger requests = new AtomicInteger();

    /** @return true if the payment is approved, false if it is denied. */
    public boolean authorize() {
        return requests.incrementAndGet() % 3 != 0;
    }

    /** Restarts the approve/approve/deny cycle (used by tests). */
    public void reset() {
        requests.set(0);
    }
}
