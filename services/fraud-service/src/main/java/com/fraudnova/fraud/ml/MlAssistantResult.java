package com.fraudnova.fraud.ml;

import java.util.List;

/** The advisory returned by the assistant. Advisory only: it never changes a decision. */
public record MlAssistantResult(String provider, String redactionLevel, String model, String narrative,
                                List<String> keyFindings, List<String> suggestedSteps, String disclaimer,
                                String generatedAt, String providerNote) {
}
