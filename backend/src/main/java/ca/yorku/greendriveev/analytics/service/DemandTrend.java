package ca.yorku.greendriveev.analytics.service;

/** Two-week moving average of an interest score, compared week over week. */
public final class DemandTrend {

    public static final String METHOD =
            "Weekly score = vehicle views + 5 x vehicles sold. Projected next 7 days = average of the last "
            + "two weekly scores. Rising: last 7 days more than 15% above the previous 7. "
            + "Falling: more than 15% below. Otherwise flat.";

    private static final int SALE_WEIGHT = 5;

    private DemandTrend() {}

    public static long score(long views, long sold) {
        return views + SALE_WEIGHT * sold;
    }

    public static String trend(long last, long previous) {
        if (last > previous * 1.15) return "RISING";
        if (last < previous * 0.85) return "FALLING";
        return "FLAT";
    }

    public static double projected(long last, long previous) {
        return (last + previous) / 2.0;
    }
}
