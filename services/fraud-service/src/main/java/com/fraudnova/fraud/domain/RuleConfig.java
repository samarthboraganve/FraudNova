package com.fraudnova.fraud.domain;

import java.util.Map;

/** Runtime configuration of one rule (loaded from the fraud_rules table). */
public record RuleConfig(String code, int weight, Map<String, Object> params, boolean enabled) {

    public int intParam(String key, int defaultValue) {
        Object v = params == null ? null : params.get(key);
        return v instanceof Number n ? n.intValue() : defaultValue;
    }

    public double doubleParam(String key, double defaultValue) {
        Object v = params == null ? null : params.get(key);
        return v instanceof Number n ? n.doubleValue() : defaultValue;
    }
}
