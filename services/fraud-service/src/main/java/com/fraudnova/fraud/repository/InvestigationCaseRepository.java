package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.InvestigationCase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface InvestigationCaseRepository extends JpaRepository<InvestigationCase, Long>, JpaSpecificationExecutor<InvestigationCase> {

    boolean existsByAlertId(Long alertId);

    Optional<InvestigationCase> findByAlertId(Long alertId);
}
