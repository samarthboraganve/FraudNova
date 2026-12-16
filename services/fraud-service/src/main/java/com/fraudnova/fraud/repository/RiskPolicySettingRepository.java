package com.fraudnova.fraud.repository;

import com.fraudnova.fraud.entity.RiskPolicySetting;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RiskPolicySettingRepository extends JpaRepository<RiskPolicySetting, Long> {

    Optional<RiskPolicySetting> findBySettingKey(String settingKey);
}
