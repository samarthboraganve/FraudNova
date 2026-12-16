package com.fraudnova.fraud.ml;

/** One SHAP factor: contribution is in log-odds; positive pushes towards fraud. */
public record MlFactor(String feature, Object value, double contribution, String direction, double impactPercent) {
}
