package com.fraudnova.user.service;

import com.fraudnova.user.entity.AuditLog;
import com.fraudnova.user.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit rows in their own transaction (REQUIRES_NEW) so that a failed login is still
 * recorded even though the surrounding login transaction rolls back.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(Long userId, String action, String details, String ipAddress) {
        AuditLog log = new AuditLog();
        log.setUserId(userId);
        log.setAction(action);
        log.setDetails(details == null ? null : details.substring(0, Math.min(details.length(), 500)));
        log.setIpAddress(ipAddress);
        repository.save(log);
    }
}
