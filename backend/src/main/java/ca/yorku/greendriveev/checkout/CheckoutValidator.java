package ca.yorku.greendriveev.checkout;

import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * PB18 / PB19 / PB20: server-side validation of payment and shipping data.
 * The browser also validates, but this class is the one that counts: nothing from the
 * client is trusted. Errors are returned per field so the form can show them.
 */
public final class CheckoutValidator {

    private CheckoutValidator() {}

    public record Shipping(String fullName, String phone, String address1, String address2,
                           String city, String province, String postalCode, String country) {}

    public record Payment(String cardholderName, String cardNumber, Integer expiryMonth,
                          Integer expiryYear, String cvv) {}

    /** Cleaned, validated data. Never contains the full card number or CVV. */
    public record Result(Shipping shipping, Shipping billing, String cardholderName, String cardBrand,
                         String cardLast4, Map<String, String> errors) {
        public boolean valid() { return errors.isEmpty(); }
    }

    public static final Set<String> PROVINCES = Set.of(
        "AB", "BC", "MB", "NB", "NL", "NS", "NT", "NU", "ON", "PE", "QC", "SK", "YT");

    private static final Pattern POSTAL = Pattern.compile("^[ABCEGHJ-NPRSTVXY]\\d[ABCEGHJ-NPRSTV-Z] ?\\d[ABCEGHJ-NPRSTV-Z]\\d$",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern PHONE_CHARS = Pattern.compile("^[0-9 ()+.-]+$");
    private static final Pattern NAME = Pattern.compile("^[\\p{L}][\\p{L} .,'-]*$");
    // Letters, digits and common address punctuation only; blocks markup like <script>.
    private static final Pattern ADDRESS = Pattern.compile("^[\\p{L}\\p{N} .,'#/&-]+$");

    public static Result validate(Shipping s, Payment p) {
        return validate(s, null, p);
    }

    /** @param b billing address, or null when it is the same as the shipping address */
    public static Result validate(Shipping s, Shipping b, Payment p) {
        Map<String, String> errors = new LinkedHashMap<>();

        if (s == null) {
            errors.put("shipping", "Shipping information is required.");
        }
        if (p == null) {
            errors.put("payment", "Payment information is required.");
        }
        if (s == null || p == null) {
            return new Result(null, null, null, null, null, errors);
        }

        // ---- PB19 shipping ----
        Shipping cleanShipping = validateAddress(s, "", true, errors);

        // ---- UC P3 billing: optional; when missing it is the same as shipping ----
        Shipping cleanBilling = cleanShipping;
        if (b != null) cleanBilling = validateAddress(b, "billing.", false, errors);

        // ---- PB18 payment ----
        String holder = trim(p.cardholderName());
        if (holder.isEmpty()) errors.put("cardholderName", "Name on card is required.");
        else if (holder.length() > 100 || !NAME.matcher(holder).matches())
            errors.put("cardholderName", "Enter the name as shown on the card.");

        String number = p.cardNumber() == null ? "" : p.cardNumber().replaceAll("[ -]", "");
        String brand = null;
        if (number.isEmpty()) {
            errors.put("cardNumber", "Card number is required.");
        } else if (!number.matches("\\d{13,19}")) {
            errors.put("cardNumber", "Card number must contain 13 to 19 digits.");
        } else {
            brand = detectBrand(number);
            if (brand == null) errors.put("cardNumber", "Only Visa, Mastercard, American Express and Discover are accepted.");
            else if (!passesLuhn(number)) errors.put("cardNumber", "That card number is not valid.");
            else if (!lengthMatchesBrand(brand, number.length())) errors.put("cardNumber", "That card number is not valid.");
        }

        Integer month = p.expiryMonth();
        Integer year = p.expiryYear();
        if (month == null || year == null) {
            errors.put("expiry", "Expiry month and year are required.");
        } else {
            if (year < 100) year += 2000; // allow two-digit years
            if (month < 1 || month > 12 || year > 2100) {
                errors.put("expiry", "Enter a valid expiry date.");
            } else if (YearMonth.of(year, month).isBefore(YearMonth.now())) {
                errors.put("expiry", "This card has expired.");
            }
        }

        String cvv = p.cvv() == null ? "" : p.cvv().trim();
        int cvvLen = "American Express".equals(brand) ? 4 : 3;
        if (cvv.isEmpty()) errors.put("cvv", "Security code is required.");
        else if (!cvv.matches("\\d{3,4}") || (brand != null && cvv.length() != cvvLen))
            errors.put("cvv", brand != null ? "Security code must be " + cvvLen + " digits." : "Enter a valid security code.");

        String last4 = number.length() >= 4 && brand != null ? number.substring(number.length() - 4) : null;
        return new Result(cleanShipping, cleanBilling, holder, brand, last4, errors);
    }

    /**
     * Validates one address and returns the cleaned copy. Error keys are prefixed (""
     * for shipping, "billing." for billing) so the form can show them next to the right field.
     */
    public static Shipping validateAddress(Shipping s, String prefix, boolean requirePhone, Map<String, String> errors) {
        String fullName = trim(s.fullName());
        if (fullName.isEmpty()) errors.put(prefix + "fullName", "Full name is required.");
        else if (fullName.length() > 100 || !NAME.matcher(fullName).matches())
            errors.put(prefix + "fullName", "Enter a valid full name.");

        String phone = trim(s.phone());
        String phoneDigits = phone.replaceAll("\\D", "");
        if (phone.isEmpty()) {
            if (requirePhone) errors.put(prefix + "phone", "Phone number is required.");
        } else if (!PHONE_CHARS.matcher(phone).matches() || phoneDigits.length() < 10 || phoneDigits.length() > 15) {
            errors.put(prefix + "phone", "Enter a valid phone number (10 to 15 digits).");
        }

        String address1 = trim(s.address1());
        if (address1.isEmpty()) errors.put(prefix + "address1", "Street address is required.");
        else if (address1.length() > 150 || !ADDRESS.matcher(address1).matches())
            errors.put(prefix + "address1", "Enter a valid street address.");

        String address2 = trim(s.address2());
        if (!address2.isEmpty() && (address2.length() > 150 || !ADDRESS.matcher(address2).matches()))
            errors.put(prefix + "address2", "Enter a valid apartment / unit.");

        String city = trim(s.city());
        if (city.isEmpty()) errors.put(prefix + "city", "City is required.");
        else if (city.length() > 80 || !NAME.matcher(city).matches())
            errors.put(prefix + "city", "Enter a valid city.");

        String province = trim(s.province()).toUpperCase();
        if (province.isEmpty()) errors.put(prefix + "province", "Province is required.");
        else if (!PROVINCES.contains(province))
            errors.put(prefix + "province", "Choose a valid Canadian province or territory.");

        String postal = trim(s.postalCode()).toUpperCase();
        if (postal.isEmpty()) errors.put(prefix + "postalCode", "Postal code is required.");
        else if (!POSTAL.matcher(postal).matches())
            errors.put(prefix + "postalCode", "Enter a valid postal code, e.g. M3J 1P3.");
        else postal = postal.replace(" ", "").replaceAll("^(.{3})(.{3})$", "$1 $2");

        String country = trim(s.country());
        if (country.isEmpty()) country = "Canada";
        if (!country.equalsIgnoreCase("Canada")) errors.put(prefix + "country", "We currently deliver within Canada only.");
        else country = "Canada";

        return new Shipping(fullName, phone, address1, address2.isEmpty() ? null : address2,
            city, province, postal, country);
    }

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s<>]+@[^@\\s<>]+\\.[^@\\s<>]{2,}$");

    /** @return an error message, or null when the email looks valid. */
    public static String validateEmail(String email) {
        String e = trim(email);
        if (e.isEmpty()) return "Email is required.";
        if (e.length() > 254 || !EMAIL.matcher(e).matches()) return "Enter a valid email address.";
        return null;
    }

    static String trim(String s) { return s == null ? "" : s.trim().replaceAll("\\s+", " "); }

    public static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    public static String detectBrand(String n) {
        if (n.startsWith("4")) return "Visa";
        if (n.matches("^(5[1-5]|2(2[2-9][1-9]|2[3-9]\\d|[3-6]\\d\\d|7[01]\\d|720)).*")) return "Mastercard";
        if (n.matches("^3[47].*")) return "American Express";
        if (n.matches("^(6011|65|64[4-9]).*")) return "Discover";
        return null;
    }

    private static boolean lengthMatchesBrand(String brand, int len) {
        return switch (brand) {
            case "American Express" -> len == 15;
            case "Visa" -> len == 13 || len == 16 || len == 19;
            default -> len == 16;
        };
    }
}
