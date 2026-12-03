package ca.yorku.greendriveev.checkout;

import ca.yorku.greendriveev.checkout.CheckoutValidator.Payment;
import ca.yorku.greendriveev.checkout.CheckoutValidator.Result;
import ca.yorku.greendriveev.checkout.CheckoutValidator.Shipping;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.*;

class CheckoutValidatorTest {

    private static Shipping ship() {
        return new Shipping("Jane Doe", "416-555-0199", "4700 Keele St", null, "Toronto", "on", "m3j1p3", "Canada");
    }

    private static Payment pay(String number, String cvv) {
        YearMonth next = YearMonth.now().plusYears(2);
        return new Payment("Jane Doe", number, next.getMonthValue(), next.getYear(), cvv);
    }

    @Test
    void validData_passes_andNormalizes() {
        Result r = CheckoutValidator.validate(ship(), pay("4111 1111 1111 1111", "123"));
        assertTrue(r.valid(), r.errors().toString());
        assertEquals("Visa", r.cardBrand());
        assertEquals("1111", r.cardLast4());
        assertEquals("M3J 1P3", r.shipping().postalCode());
        assertEquals("ON", r.shipping().province());
    }

    @Test
    void brands_areDetected() {
        assertEquals("Mastercard", CheckoutValidator.validate(ship(), pay("5555555555554444", "123")).cardBrand());
        assertEquals("American Express", CheckoutValidator.validate(ship(), pay("378282246310005", "1234")).cardBrand());
        assertEquals("Discover", CheckoutValidator.validate(ship(), pay("6011111111111117", "123")).cardBrand());
    }

    @Test
    void badLuhn_isRejected() {
        Result r = CheckoutValidator.validate(ship(), pay("4111111111111112", "123"));
        assertTrue(r.errors().containsKey("cardNumber"));
    }

    @Test
    void nonDigitsAndShortNumbers_areRejected() {
        assertTrue(CheckoutValidator.validate(ship(), pay("4111-abcd-1111-1111", "123")).errors().containsKey("cardNumber"));
        assertTrue(CheckoutValidator.validate(ship(), pay("4111", "123")).errors().containsKey("cardNumber"));
        assertTrue(CheckoutValidator.validate(ship(), pay("", "123")).errors().containsKey("cardNumber"));
    }

    @Test
    void expiredCard_isRejected_currentMonthAccepted() {
        YearMonth past = YearMonth.now().minusMonths(1);
        Result expired = CheckoutValidator.validate(ship(),
            new Payment("Jane Doe", "4111111111111111", past.getMonthValue(), past.getYear(), "123"));
        assertEquals("This card has expired.", expired.errors().get("expiry"));

        YearMonth now = YearMonth.now();
        Result ok = CheckoutValidator.validate(ship(),
            new Payment("Jane Doe", "4111111111111111", now.getMonthValue(), now.getYear(), "123"));
        assertFalse(ok.errors().containsKey("expiry"));
    }

    @Test
    void invalidMonth_isRejected() {
        Result r = CheckoutValidator.validate(ship(),
            new Payment("Jane Doe", "4111111111111111", 13, YearMonth.now().getYear() + 1, "123"));
        assertTrue(r.errors().containsKey("expiry"));
    }

    @Test
    void cvvLength_dependsOnBrand() {
        assertTrue(CheckoutValidator.validate(ship(), pay("4111111111111111", "1234")).errors().containsKey("cvv"));
        assertTrue(CheckoutValidator.validate(ship(), pay("378282246310005", "123")).errors().containsKey("cvv"));
        assertTrue(CheckoutValidator.validate(ship(), pay("4111111111111111", "12a")).errors().containsKey("cvv"));
    }

    @Test
    void shippingFields_areValidated() {
        Result r = CheckoutValidator.validate(
            new Shipping("", "123", "<script>", null, "", "XX", "12345", "USA"),
            pay("4111111111111111", "123"));
        for (String f : new String[]{"fullName", "phone", "address1", "city", "province", "postalCode", "country"}) {
            assertTrue(r.errors().containsKey(f), "expected error for " + f);
        }
    }

    @Test
    void missingSections_areReported() {
        assertTrue(CheckoutValidator.validate(null, null).errors().keySet().containsAll(java.util.List.of("shipping", "payment")));
    }

    @Test
    void result_neverExposesFullCardNumberOrCvv() {
        Result r = CheckoutValidator.validate(ship(), pay("4111111111111111", "123"));
        String dump = r.toString();
        assertFalse(dump.contains("4111111111111111"));
        assertFalse(dump.contains("123"));
    }

    @Test
    void taxRates() {
        assertEquals(0.13, TaxCalculator.rate("ON"));
        assertEquals(0.05, TaxCalculator.rate("AB"));
        assertEquals(1.24, TaxCalculator.round2(1.2399));
    }
}
