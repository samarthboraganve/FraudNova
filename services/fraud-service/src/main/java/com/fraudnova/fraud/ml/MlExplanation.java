package com.fraudnova.fraud.ml;

import java.util.List;

/** Response of the ML service's POST /explain; also returned unchanged by GET /api/fraud/assessments/{id}/explanation. */
public record MlExplanation(double baseValue, double baseProbability, double logOdds, double probability,
                            String unit, String modelVersion, List<MlFactor> factors) {
}
