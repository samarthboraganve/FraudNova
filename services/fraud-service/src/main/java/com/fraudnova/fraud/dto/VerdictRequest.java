package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.entity.CaseVerdict;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerdictRequest(
        @NotNull(message = "verdict is required (FRAUD or LEGITIMATE)") CaseVerdict verdict,
        @Size(max = 2000, message = "Note must be at most 2000 characters") String note) {
}
