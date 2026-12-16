package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
