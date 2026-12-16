package com.fraudnova.fraud.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record UpdateRuleRequest(
        @NotNull(message = "weight is required") @Min(value = 0, message = "weight must be 0-100") @Max(value = 100, message = "weight must be 0-100") Integer weight,
        @NotNull(message = "enabled is required") Boolean enabled,
        @NotNull(message = "parameters are required") Map<String, Number> parameters) {
}
