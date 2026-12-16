package com.fraudnova.fraud.domain;

import java.util.List;

public record RuleEvaluation(int score, List<RuleMatch> matches) {
}
