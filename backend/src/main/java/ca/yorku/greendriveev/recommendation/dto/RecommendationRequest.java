package ca.yorku.greendriveev.recommendation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record RecommendationRequest(
        @NotNull @PositiveOrZero Integer dailyCommuteKm,
        @NotNull ChargingHabit chargingHabit
) {}