package com.fraudnova.fraud.service;

import com.fraudnova.fraud.dto.AssessmentResponse;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.FraudAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssessmentService {

    private final FraudAssessmentRepository repository;
    private final FraudAlertRepository alertRepository;

    public AssessmentService(FraudAssessmentRepository repository, FraudAlertRepository alertRepository) {
        this.repository = repository;
        this.alertRepository = alertRepository;
    }

    @Transactional(readOnly = true)
    public AssessmentResponse getByTransactionId(String transactionId) {
        return repository.findByTransactionId(transactionId)
                .map(a -> AssessmentResponse.from(a, alertRepository.findByAssessmentId(a.getId()).orElse(null)))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No fraud assessment for " + transactionId + " (it may still be under analysis)"));
    }
}
