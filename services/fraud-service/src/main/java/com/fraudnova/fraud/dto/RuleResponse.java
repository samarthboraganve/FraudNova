package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.entity.FraudRuleEntity;

import java.time.Instant;
import java.util.Map;

public record RuleResponse(Long id, String code, String name, String description, int weight,
                           Map<String, Object> parameters, boolean enabled, Instant updatedAt) {

    public static RuleResponse from(FraudRuleEntity r) {
        return new RuleResponse(r.getId(), r.getCode(), r.getName(), r.getDescription(), r.getWeight(),
                r.getParameters(), r.isEnabled(), r.getUpdatedAt());
    }
}
