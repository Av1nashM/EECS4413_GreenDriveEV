package ca.yorku.greendriveev.loan;

import ca.yorku.greendriveev.loan.dto.LoanEstimateRequest;
import ca.yorku.greendriveev.loan.dto.LoanEstimateResponse;
import ca.yorku.greendriveev.loan.service.LoanService;
import ca.yorku.greendriveev.loan.service.LoanServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoanServiceTest {

    private final LoanService loans = new LoanServiceImpl();

    private LoanEstimateResponse estimate(String price, String down, String rate, int months) {
        return loans.estimate(new LoanEstimateRequest(
                new BigDecimal(price), new BigDecimal(down), new BigDecimal(rate), months));
    }

    @Test
    void standardAmortization() {
        LoanEstimateResponse r = estimate("25000", "5000", "6", 60);
        assertEquals(new BigDecimal("20000.00"), r.loanAmount());
        assertEquals(new BigDecimal("386.66"), r.monthlyPayment());
        assertEquals(new BigDecimal("23199.36"), r.totalPaid());
        assertEquals(new BigDecimal("3199.36"), r.totalInterest());
    }

    @Test
    void zeroInterest_dividesEvenly_andNeverShowsNegativeInterest() {
        LoanEstimateResponse r = estimate("10000", "0", "0", 3);
        assertEquals(new BigDecimal("3333.33"), r.monthlyPayment());
        assertEquals(new BigDecimal("10000.00"), r.totalPaid());
        assertEquals(new BigDecimal("0.00"), r.totalInterest());
    }

    @Test
    void fullDownPayment_meansNothingToPay() {
        LoanEstimateResponse r = estimate("30000", "30000", "5", 48);
        assertEquals(new BigDecimal("0.00"), r.monthlyPayment());
        assertEquals(new BigDecimal("0.00"), r.totalPaid());
        assertEquals(new BigDecimal("0.00"), r.totalInterest());
    }
}
