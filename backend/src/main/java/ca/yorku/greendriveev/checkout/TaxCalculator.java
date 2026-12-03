package ca.yorku.greendriveev.checkout;

import java.util.Map;

/** Combined sales tax (GST/HST/PST/QST) by shipping province. Rates are illustrative. */
public final class TaxCalculator {

    private TaxCalculator() {}

    private static final Map<String, Double> RATES = Map.ofEntries(
        Map.entry("ON", 0.13), Map.entry("NB", 0.15), Map.entry("NL", 0.15), Map.entry("NS", 0.15),
        Map.entry("PE", 0.15), Map.entry("AB", 0.05), Map.entry("NT", 0.05), Map.entry("NU", 0.05),
        Map.entry("YT", 0.05), Map.entry("BC", 0.12), Map.entry("MB", 0.12), Map.entry("SK", 0.11),
        Map.entry("QC", 0.14975));

    public static double rate(String province) { return RATES.getOrDefault(province, 0.13); }

    /** Rounds to whole cents. */
    public static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
