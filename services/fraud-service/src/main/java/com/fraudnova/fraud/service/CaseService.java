package com.fraudnova.fraud.service;

import com.fraudnova.fraud.dto.CaseResponse;
import com.fraudnova.fraud.dto.PageResponse;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.CaseNote;
import com.fraudnova.fraud.entity.CaseVerdict;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.entity.InvestigationCase;
import com.fraudnova.fraud.event.EventEnvelope;
import com.fraudnova.fraud.event.FraudDecisionEvent;
import com.fraudnova.fraud.event.OutboundEvent;
import com.fraudnova.fraud.event.Topics;
import com.fraudnova.fraud.exception.BadRequestException;
import com.fraudnova.fraud.exception.DuplicateResourceException;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.InvestigationCaseRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class CaseService {

    private final InvestigationCaseRepository caseRepository;
    private final FraudAlertRepository alertRepository;
    private final AuditService auditService;
    private final ApplicationEventPublisher eventPublisher;

    public CaseService(InvestigationCaseRepository caseRepository, FraudAlertRepository alertRepository,
                       AuditService auditService, ApplicationEventPublisher eventPublisher) {
        this.caseRepository = caseRepository;
        this.alertRepository = alertRepository;
        this.auditService = auditService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public CaseResponse open(Long alertId, Long analystId) {
        FraudAlert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("Alert " + alertId + " not found"));
        if (caseRepository.existsByAlertId(alertId)) {
            throw new DuplicateResourceException("A case already exists for alert " + alertId);
        }
        InvestigationCase c = new InvestigationCase();
        c.setAlert(alert);
        c.setAssignedAnalystId(analystId);
        c.setVerdict(CaseVerdict.UNDECIDED);
        c.setOpenedAt(Instant.now());
        InvestigationCase saved = caseRepository.save(c);
        alert.setStatus(AlertStatus.INVESTIGATING);
        alertRepository.save(alert);
        auditService.record(analystId, "CASE_OPENED", "case:" + saved.getId(), "alert=" + alertId);
        return CaseResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<CaseResponse> list(CaseVerdict verdict, Long assignedTo, Pageable pageable) {
        Specification<InvestigationCase> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (verdict != null) {
                predicates.add(cb.equal(root.get("verdict"), verdict));
            }
            if (assignedTo != null) {
                predicates.add(cb.equal(root.get("assignedAnalystId"), assignedTo));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return PageResponse.from(caseRepository.findAll(spec, pageable), CaseResponse::from);
    }

    @Transactional(readOnly = true)
    public CaseResponse get(Long id) {
        return CaseResponse.from(find(id));
    }

    @Transactional(readOnly = true)
    public CaseResponse getByAlert(Long alertId) {
        return caseRepository.findByAlertId(alertId).map(CaseResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("No case has been opened for alert " + alertId));
    }

    @Transactional
    public CaseResponse addNote(Long id, String text, Long authorId) {
        InvestigationCase c = find(id);
        appendNote(c, text, authorId);
        InvestigationCase saved = caseRepository.save(c);
        auditService.record(authorId, "CASE_NOTE_ADDED", "case:" + id, null);
        return CaseResponse.from(saved);
    }

    /**
     * Closes the case with a human verdict and tells the transaction-service the final outcome:
     * FRAUD -> BLOCK, LEGITIMATE -> ALLOW. The analyst's judgement overrides the automated decision.
     */
    @Transactional
    public CaseResponse setVerdict(Long id, CaseVerdict verdict, String note, Long analystId) {
        if (verdict == null || verdict == CaseVerdict.UNDECIDED) {
            throw new BadRequestException("Verdict must be FRAUD or LEGITIMATE");
        }
        InvestigationCase c = find(id);
        if (c.isClosed()) {
            throw new BadRequestException("Case " + id + " is already closed");
        }
        c.setVerdict(verdict);
        c.setClosedAt(Instant.now());
        if (note != null && !note.isBlank()) {
            appendNote(c, note, analystId);
        }
        FraudAlert alert = c.getAlert();
        alert.setStatus(AlertStatus.CLOSED);
        alertRepository.save(alert);
        InvestigationCase saved = caseRepository.save(c);

        FraudAssessment a = alert.getAssessment();
        String decision = verdict == CaseVerdict.FRAUD ? "BLOCK" : "ALLOW";
        FraudDecisionEvent payload = new FraudDecisionEvent(a.getTransactionId(), a.getFinalScore(),
                a.getRiskCategory().name(), decision, a.isMlAvailable(), "Analyst verdict: " + verdict + " (case " + id + ")");
        eventPublisher.publishEvent(new OutboundEvent(Topics.FRAUD_DECISION, a.getTransactionId(),
                EventEnvelope.of("FraudDecision", payload)));
        auditService.record(analystId, "CASE_VERDICT", "case:" + id, verdict.name());
        return CaseResponse.from(saved);
    }

    private InvestigationCase find(Long id) {
        return caseRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Case " + id + " not found"));
    }

    private void appendNote(InvestigationCase c, String text, Long authorId) {
        CaseNote n = new CaseNote();
        n.setInvestigationCase(c);
        n.setAuthorId(authorId);
        n.setNote(text.trim());
        c.getNotes().add(n);
    }
}
