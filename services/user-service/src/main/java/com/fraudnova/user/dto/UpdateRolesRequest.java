package com.fraudnova.user.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;

import java.util.Set;

public record UpdateRolesRequest(
        @NotEmpty(message = "At least one role is required")
        Set<@Pattern(regexp = "ADMIN|FRAUD_ANALYST|USER", message = "Role must be ADMIN, FRAUD_ANALYST or USER") String> roles) {
}
