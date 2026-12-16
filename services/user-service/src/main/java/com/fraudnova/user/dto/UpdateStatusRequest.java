package com.fraudnova.user.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull(message = "enabled is required") Boolean enabled) {
}
