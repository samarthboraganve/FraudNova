package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.policy.RiskPolicy;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record PolicyRequest(
        @NotNull @DecimalMin("0.0") Double weightRule,
        @NotNull @DecimalMin("0.0") Double weightMl,
        @NotNull Integer mediumThreshold,
        @NotNull Integer highThreshold,
        @NotNull Integer criticalThreshold,
        @NotNull RiskCategory reviewMinCategory,
        @NotNull RiskCategory blockMinCategory,
        @NotNull Boolean mlEnabled,
        @NotNull Integer mlTimeoutMs) {

    public RiskPolicy toPolicy() {
        return new RiskPolicy(weightRule, weightMl, mediumThreshold, highThreshold, criticalThreshold,
                reviewMinCategory, blockMinCategory, mlEnabled, mlTimeoutMs);
    }
}
