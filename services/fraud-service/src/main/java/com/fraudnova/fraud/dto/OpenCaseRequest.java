package com.fraudnova.fraud.dto;

import jakarta.validation.constraints.NotNull;

public record OpenCaseRequest(@NotNull(message = "alertId is required") Long alertId) {
}
