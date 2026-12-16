package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.dto.PolicyRequest;
import com.fraudnova.fraud.entity.RiskPolicySetting;
import com.fraudnova.fraud.exception.BadRequestException;
import com.fraudnova.fraud.policy.RiskPolicy;
import com.fraudnova.fraud.repository.RiskPolicySettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PolicyServiceTest {

    @Mock RiskPolicySettingRepository repository;
    @Mock AuditService auditService;
    @InjectMocks PolicyService service;

    private RiskPolicySetting setting(String key, String value) {
        RiskPolicySetting s = new RiskPolicySetting();
        s.setSettingKey(key);
        s.setSettingValue(value);
        s.setDescription(key);
        return s;
    }

    @Test
    void currentReadsTheStoredSettings() {
        when(repository.findAll()).thenReturn(List.of(setting("threshold.medium", "20"), setting("threshold.high", "50"),
                setting("threshold.critical", "90")));
        RiskPolicy p = service.current();
        assertEquals(20, p.mediumThreshold());
        assertEquals(90, p.criticalThreshold());
    }

    @Test
    void corruptSettingsFallBackToDefaultsInsteadOfStoppingFraudDetection() {
        when(repository.findAll()).thenReturn(List.of(setting("threshold.high", "not-a-number")));
        assertEquals(RiskPolicy.defaults(), service.current());
    }

    @Test
    void updateRejectsAnInvalidPolicyAndSavesNothing() {
        PolicyRequest bad = new PolicyRequest(0.6, 0.4, 70, 60, 80, RiskCategory.MEDIUM, RiskCategory.CRITICAL, true, 2000);
        assertThrows(BadRequestException.class, () -> service.update(bad, 1L));
        verify(repository, never()).save(any());
    }

    @Test
    void updateWritesEverySettingAndAudits() {
        when(repository.findBySettingKey(any())).thenReturn(Optional.empty());
        PolicyRequest ok = new PolicyRequest(0.5, 0.5, 25, 55, 85, RiskCategory.MEDIUM, RiskCategory.CRITICAL, true, 1500);

        RiskPolicy saved = service.update(ok, 1L);

        assertEquals(85, saved.criticalThreshold());
        verify(repository, times(9)).save(any(RiskPolicySetting.class));
        verify(auditService).record(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.eq("POLICY_UPDATED"),
                org.mockito.ArgumentMatchers.eq("policy"), org.mockito.ArgumentMatchers.anyString());
    }
}
