package com.fraudnova.fraud.service;

import com.fraudnova.fraud.dto.RuleResponse;
import com.fraudnova.fraud.dto.UpdateRuleRequest;
import com.fraudnova.fraud.entity.FraudRuleEntity;
import com.fraudnova.fraud.exception.BadRequestException;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.repository.FraudRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class RuleService {

    private final FraudRuleRepository repository;
    private final AuditService auditService;

    public RuleService(FraudRuleRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<RuleResponse> list() {
        return repository.findAllByOrderByIdAsc().stream().map(RuleResponse::from).toList();
    }

    @Transactional
    public RuleResponse update(Long id, UpdateRuleRequest request, Long actorId) {
        FraudRuleEntity rule = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rule " + id + " not found"));

        Map<String, Object> merged = new LinkedHashMap<>(rule.getParameters());
        for (Map.Entry<String, Number> entry : request.parameters().entrySet()) {
            if (!merged.containsKey(entry.getKey())) {
                throw new BadRequestException("Unknown parameter '" + entry.getKey() + "' for rule " + rule.getCode()
                        + "; allowed: " + merged.keySet());
            }
            if (entry.getValue() == null || entry.getValue().doubleValue() < 0) {
                throw new BadRequestException("Parameter '" + entry.getKey() + "' must be a non-negative number");
            }
            merged.put(entry.getKey(), entry.getValue());
        }
        rule.setWeight(request.weight());
        rule.setEnabled(request.enabled());
        rule.setParameters(merged);   // a new map instance, so Hibernate always notices the JSON change
        FraudRuleEntity saved = repository.save(rule);
        auditService.record(actorId, "RULE_UPDATED", "rule:" + rule.getCode(),
                "weight=" + request.weight() + " enabled=" + request.enabled() + " params=" + merged);
        return RuleResponse.from(saved);
    }
}
