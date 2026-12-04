package ca.yorku.greendriveev.analytics.service;

/** A simple, explainable ESTIMATE from age and mileage. Nothing here is measured from a battery. */
public final class BatteryHealthEstimator {

    public static final String METHOD =
            "Estimated health % = 100 - 1.5 x age in years - 0.75 x (mileage / 10,000 km), "
            + "limited to 50-100. Pre-owned means mileage above 0. Not a battery measurement. "
            + "Good: 90 or more, Fair: 80 to under 90, Watch: under 80.";

    private BatteryHealthEstimator() {}

    public static double estimate(int ageYears, int mileageKm) {
        double health = 100 - 1.5 * Math.max(0, ageYears) - 0.75 * (Math.max(0, mileageKm) / 10_000.0);
        return Math.round(Math.max(50, Math.min(100, health)) * 10) / 10.0;
    }
}
