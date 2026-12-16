package com.fraudnova.fraud.ml;

public record MlPrediction(double fraudProbability, String predictionLabel, String modelVersion) {
}
