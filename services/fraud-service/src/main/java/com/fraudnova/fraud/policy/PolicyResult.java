package com.fraudnova.fraud.policy;

import com.fraudnova.fraud.domain.Decision;
import com.fraudnova.fraud.domain.RiskCategory;

public record PolicyResult(int finalScore, RiskCategory category, Decision decision, boolean mlUsed) {
}
