package com.fraudnova.fraud.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddNoteRequest(
        @NotBlank(message = "Note is required")
        @Size(max = 2000, message = "Note must be at most 2000 characters")
        String note) {
}
