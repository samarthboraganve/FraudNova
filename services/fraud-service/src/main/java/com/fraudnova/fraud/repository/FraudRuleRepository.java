package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.FraudRuleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FraudRuleRepository extends JpaRepository<FraudRuleEntity, Long> {

    List<FraudRuleEntity> findAllByOrderByIdAsc();
}
