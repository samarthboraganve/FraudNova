package com.fraudnova.fraud.service;

import com.fraudnova.fraud.dto.PolicyRequest;
import com.fraudnova.fraud.entity.RiskPolicySetting;
import com.fraudnova.fraud.exception.BadRequestException;
import com.fraudnova.fraud.policy.RiskPolicy;
import com.fraudnova.fraud.repository.RiskPolicySettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;

/** Reads and updates the decision policy stored in risk_policy_settings. */
@Service
public class PolicyService {

    private static final Logger log = LoggerFactory.getLogger(PolicyService.class);

    private final RiskPolicySettingRepository repository;
    private final AuditService auditService;

    public PolicyService(RiskPolicySettingRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    /** Corrupt settings must never stop fraud detection: fall back to safe defaults and log loudly. */
    @Transactional(readOnly = true)
    public RiskPolicy current() {
        Map<String, String> values = new HashMap<>();
        repository.findAll().forEach(s -> values.put(s.getSettingKey(), s.getSettingValue()));
        try {
            return RiskPolicy.fromSettings(values);
        } catch (IllegalArgumentException ex) {
            log.error("Invalid risk policy in database, using defaults: {}", ex.getMessage());
            return RiskPolicy.defaults();
        }
    }

    @Transactional
    public RiskPolicy update(PolicyRequest request, Long actorId) {
        RiskPolicy policy = request.toPolicy();
        try {
            policy.validate();
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(ex.getMessage());
        }
        policy.toSettings().forEach((key, value) -> {
            RiskPolicySetting setting = repository.findBySettingKey(key).orElseGet(() -> {
                RiskPolicySetting s = new RiskPolicySetting();
                s.setSettingKey(key);
                s.setDescription(key);
                return s;
            });
            setting.setSettingValue(value);
            repository.save(setting);
        });
        auditService.record(actorId, "POLICY_UPDATED", "policy", policy.toSettings().toString());
        return policy;
    }
}
