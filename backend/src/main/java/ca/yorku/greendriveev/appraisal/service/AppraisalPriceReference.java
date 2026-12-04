package ca.yorku.greendriveev.appraisal.service;

import java.math.BigDecimal;

public record AppraisalPriceReference(
        int comparableCount,
        BigDecimal medianAskingPriceCad,
        BigDecimal medianMileageKm
) {}