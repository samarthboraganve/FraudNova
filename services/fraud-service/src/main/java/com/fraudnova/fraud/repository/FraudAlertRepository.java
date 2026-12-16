package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.FraudAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import com.fraudnova.fraud.entity.AlertStatus;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Collection;
import java.util.Optional;

public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long>, JpaSpecificationExecutor<FraudAlert> {

    long countByStatus(AlertStatus status);

    Optional<FraudAlert> findByAssessmentId(Long assessmentId);

    long countBySeverityIn(Collection<String> severities);
}
