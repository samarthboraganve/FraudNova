package com.fraudnova.fraud.domain;

/** Ordered from least to most severe, so ordinal() comparisons are meaningful. */
public enum RiskCategory {
    LOW, MEDIUM, HIGH, CRITICAL;

    public boolean isAtLeast(RiskCategory other) {
        return this.ordinal() >= other.ordinal();
    }
}
