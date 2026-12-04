package ca.yorku.greendriveev.loan.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** annualRate is a percentage, e.g. 6.99 means 6.99% per year. */
public record LoanEstimateRequest(
        @NotNull @DecimalMin("0.01") @DecimalMax("10000000") BigDecimal price,
        @NotNull @DecimalMin("0") BigDecimal downPayment,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal annualRate,
        @NotNull @Min(1) @Max(120) Integer termMonths) {

    @JsonIgnore
    @AssertTrue(message = "Down payment cannot be more than the price.")
    public boolean isDownPaymentWithinPrice() {
        return price == null || downPayment == null || downPayment.compareTo(price) <= 0;
    }
}
