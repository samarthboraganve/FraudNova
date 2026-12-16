package com.fraudnova.fraud.service;

import com.fraudnova.fraud.dto.AlertResponse;
import com.fraudnova.fraud.dto.PageResponse;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class AlertService {

    private final FraudAlertRepository repository;
    private final AuditService auditService;

    public AlertService(FraudAlertRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AlertResponse> list(AlertStatus status, String severity, Pageable pageable) {
        Specification<FraudAlert> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (severity != null && !severity.isBlank()) {
                predicates.add(cb.equal(root.get("severity"), severity.trim().toUpperCase()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return PageResponse.from(repository.findAll(spec, pageable), AlertResponse::from);
    }

    @Transactional(readOnly = true)
    public AlertResponse get(Long id) {
        return repository.findById(id).map(AlertResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Alert " + id + " not found"));
    }

    @Transactional
    public AlertResponse updateStatus(Long id, AlertStatus status, Long actorId) {
        FraudAlert alert = repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Alert " + id + " not found"));
        AlertStatus old = alert.getStatus();
        alert.setStatus(status);
        FraudAlert saved = repository.save(alert);
        auditService.record(actorId, "ALERT_STATUS_CHANGED", "alert:" + id, old + " -> " + status);
        return AlertResponse.from(saved);
    }
}
