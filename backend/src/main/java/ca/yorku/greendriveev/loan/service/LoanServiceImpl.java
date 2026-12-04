package ca.yorku.greendriveev.loan.service;

import ca.yorku.greendriveev.loan.dto.LoanEstimateRequest;
import ca.yorku.greendriveev.loan.dto.LoanEstimateResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Standard amortization: payment = P * r / (1 - (1 + r)^-n), where P is the amount borrowed,
 * r the monthly rate and n the number of months. With no interest it is simply P / n.
 */
@Service
public class LoanServiceImpl implements LoanService {

    @Override
    public LoanEstimateResponse estimate(LoanEstimateRequest request) {
        double principal = request.price().subtract(request.downPayment()).doubleValue();
        double monthlyRate = request.annualRate().doubleValue() / 100 / 12;
        int months = request.termMonths();

        // expm1/log1p keep precision when the rate is very small
        double payment = monthlyRate == 0
                ? principal / months
                : principal * monthlyRate / -Math.expm1(-months * Math.log1p(monthlyRate));

        BigDecimal loanAmount = cents(principal);
        // Total comes from the unrounded payment, so rounding can't produce negative interest.
        BigDecimal totalPaid = cents(payment * months);

        return new LoanEstimateResponse(
                loanAmount, cents(payment), totalPaid, totalPaid.subtract(loanAmount), months);
    }

    private static BigDecimal cents(double amount) {
        return BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
    }
}
