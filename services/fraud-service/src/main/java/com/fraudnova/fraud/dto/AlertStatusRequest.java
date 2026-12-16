package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.entity.AlertStatus;
import jakarta.validation.constraints.NotNull;

public record AlertStatusRequest(@NotNull(message = "status is required") AlertStatus status) {
}
