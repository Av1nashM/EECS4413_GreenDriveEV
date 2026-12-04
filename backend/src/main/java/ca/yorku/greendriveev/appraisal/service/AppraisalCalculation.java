package ca.yorku.greendriveev.appraisal.service;

import java.math.BigDecimal;

public record AppraisalCalculation(
        String rulesVersion,
        AppraisalPriceReference reference,
        BigDecimal mileageAdjustmentPercent,
        int conditionAdjustmentPercent,
        int accidentAdjustmentPercent,
        BigDecimal estimatedValueCad
) {}