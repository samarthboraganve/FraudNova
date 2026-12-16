package com.fraudnova.fraud.service;

import com.fraudnova.fraud.domain.RiskCategory;
import com.fraudnova.fraud.dto.CaseResponse;
import com.fraudnova.fraud.entity.AlertStatus;
import com.fraudnova.fraud.entity.CaseVerdict;
import com.fraudnova.fraud.entity.FraudAlert;
import com.fraudnova.fraud.entity.FraudAssessment;
import com.fraudnova.fraud.entity.InvestigationCase;
import com.fraudnova.fraud.event.FraudDecisionEvent;
import com.fraudnova.fraud.event.OutboundEvent;
import com.fraudnova.fraud.exception.BadRequestException;
import com.fraudnova.fraud.exception.DuplicateResourceException;
import com.fraudnova.fraud.exception.ResourceNotFoundException;
import com.fraudnova.fraud.repository.FraudAlertRepository;
import com.fraudnova.fraud.repository.InvestigationCaseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CaseServiceTest {

    @Mock InvestigationCaseRepository caseRepository;
    @Mock FraudAlertRepository alertRepository;
    @Mock AuditService auditService;
    @Mock ApplicationEventPublisher eventPublisher;

    private CaseService service;
    private FraudAlert alert;

    @BeforeEach
    void setUp() {
        service = new CaseService(caseRepository, alertRepository, auditService, eventPublisher);

        FraudAssessment assessment = new FraudAssessment();
        assessment.setTransactionId("TXN-7");
        assessment.setFinalScore(72);
        assessment.setRiskCategory(RiskCategory.HIGH);
        alert = new FraudAlert();
        alert.setId(5L);
        alert.setAssessment(assessment);
        alert.setSeverity("HIGH");
        alert.setStatus(AlertStatus.OPEN);

        lenient().when(caseRepository.save(any(InvestigationCase.class))).thenAnswer(inv -> {
            InvestigationCase c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(9L);
            }
            return c;
        });
    }

    private InvestigationCase openCase() {
        InvestigationCase c = new InvestigationCase();
        c.setId(9L);
        c.setAlert(alert);
        c.setAssignedAnalystId(3L);
        c.setOpenedAt(java.time.Instant.now());
        return c;
    }

    @Test
    void openingACaseMovesTheAlertToInvestigating() {
        when(alertRepository.findById(5L)).thenReturn(Optional.of(alert));
        when(caseRepository.existsByAlertId(5L)).thenReturn(false);

        CaseResponse response = service.open(5L, 3L);

        assertEquals(9L, response.id());
        assertEquals("TXN-7", response.transactionId());
        assertEquals(CaseVerdict.UNDECIDED, response.verdict());
        assertEquals(AlertStatus.INVESTIGATING, alert.getStatus());
        verify(auditService).record(3L, "CASE_OPENED", "case:9", "alert=5");
    }

    @Test
    void caseCanBeFoundByItsAlert() {
        InvestigationCase c = openCase();
        when(caseRepository.findByAlertId(5L)).thenReturn(Optional.of(c));
        assertEquals(9L, service.getByAlert(5L).id());
        when(caseRepository.findByAlertId(6L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getByAlert(6L));
    }

    @Test
    void secondCaseForTheSameAlertIsRejected() {
        when(alertRepository.findById(5L)).thenReturn(Optional.of(alert));
        when(caseRepository.existsByAlertId(5L)).thenReturn(true);
        assertThrows(DuplicateResourceException.class, () -> service.open(5L, 3L));
        verify(caseRepository, never()).save(any());
    }

    @Test
    void openingACaseForAnUnknownAlertFails() {
        when(alertRepository.findById(404L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.open(404L, 3L));
    }

    @Test
    void fraudVerdictClosesTheCaseAndTellsTheTransactionServiceToBlock() {
        InvestigationCase c = openCase();
        when(caseRepository.findById(9L)).thenReturn(Optional.of(c));

        CaseResponse response = service.setVerdict(9L, CaseVerdict.FRAUD, "Cardholder confirmed fraud", 3L);

        assertEquals(CaseVerdict.FRAUD, response.verdict());
        assertNotNull(response.closedAt());
        assertEquals(AlertStatus.CLOSED, alert.getStatus());
        assertEquals(1, response.notes().size());

        ArgumentCaptor<OutboundEvent> captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals("fraud.decision", captor.getValue().topic());
        FraudDecisionEvent payload = (FraudDecisionEvent) captor.getValue().envelope().payload();
        assertEquals("BLOCK", payload.decision());
        assertEquals("TXN-7", payload.transactionId());
    }

    @Test
    void legitimateVerdictAllowsTheTransaction() {
        when(caseRepository.findById(9L)).thenReturn(Optional.of(openCase()));

        service.setVerdict(9L, CaseVerdict.LEGITIMATE, null, 3L);

        ArgumentCaptor<OutboundEvent> captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertEquals("ALLOW", ((FraudDecisionEvent) captor.getValue().envelope().payload()).decision());
    }

    @Test
    void aClosedCaseCannotReceiveAnotherVerdict() {
        InvestigationCase c = openCase();
        c.setClosedAt(java.time.Instant.now());
        when(caseRepository.findById(9L)).thenReturn(Optional.of(c));
        assertThrows(BadRequestException.class, () -> service.setVerdict(9L, CaseVerdict.FRAUD, null, 3L));
        verify(eventPublisher, never()).publishEvent(any(OutboundEvent.class));
    }

    @Test
    void undecidedIsNotAValidVerdict() {
        assertThrows(BadRequestException.class, () -> service.setVerdict(9L, CaseVerdict.UNDECIDED, null, 3L));
        assertThrows(BadRequestException.class, () -> service.setVerdict(9L, null, null, 3L));
    }

    @Test
    void notesAreAppendedWithTheirAuthor() {
        when(caseRepository.findById(9L)).thenReturn(Optional.of(openCase()));

        CaseResponse response = service.addNote(9L, "  Called the customer  ", 3L);

        assertEquals(1, response.notes().size());
        assertEquals("Called the customer", response.notes().get(0).note());
        assertEquals(3L, response.notes().get(0).authorId());
    }
}
