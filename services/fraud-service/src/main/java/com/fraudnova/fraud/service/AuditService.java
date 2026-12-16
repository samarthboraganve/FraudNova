package com.fraudnova.fraud.service;

import com.fraudnova.fraud.entity.AuditLog;
import com.fraudnova.fraud.repository.AuditLogRepository;
import org.springframework.stereotype.Service;

/** Joins the caller's transaction, so an audit row exists exactly when the audited change was committed. */
@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void record(Long actorId, String action, String entityRef, String details) {
        AuditLog log = new AuditLog();
        log.setActorId(actorId);
        log.setAction(action);
        log.setEntityRef(entityRef);
        log.setDetails(details == null ? null : details.substring(0, Math.min(details.length(), 500)));
        repository.save(log);
    }
}
