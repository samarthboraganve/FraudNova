package com.fraudnova.fraud.ml;

import java.util.List;

/**
 * Sent to the ML service's assistant endpoint. It contains scores, rule matches and features only: no notes, names,
 * emails or merchant names. The ML service redacts it further before any external model could see it.
 */
public record MlAssistRequest(String transactionId, String accountId, MlFeatures features, int ruleScore,
                              List<MlRuleMatch> ruleMatches, int finalScore, String riskCategory, String decision,
                              Double mlProbability) {
}
