package ca.yorku.greendriveev.loan.dto;

import java.math.BigDecimal;

/** All amounts in dollars and cents. totalPaid covers the loan payments, not the down payment. */
public record LoanEstimateResponse(
        BigDecimal loanAmount,
        BigDecimal monthlyPayment,
        BigDecimal totalPaid,
        BigDecimal totalInterest,
        int termMonths) {
}
