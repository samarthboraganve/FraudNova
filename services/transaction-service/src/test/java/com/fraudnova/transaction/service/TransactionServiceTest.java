package com.fraudnova.transaction.service;

import com.fraudnova.transaction.dto.CreateTransactionRequest;
import com.fraudnova.transaction.dto.TransactionResponse;
import com.fraudnova.transaction.dto.TransactionStats;
import com.fraudnova.transaction.entity.Channel;
import com.fraudnova.transaction.entity.PaymentStatus;
import com.fraudnova.transaction.entity.Transaction;
import com.fraudnova.transaction.entity.TransactionStatus;
import com.fraudnova.transaction.entity.TransactionStatusHistory;
import com.fraudnova.transaction.event.OutboundEvent;
import com.fraudnova.transaction.event.TransactionCreatedEvent;
import com.fraudnova.transaction.exception.ResourceNotFoundException;
import com.fraudnova.transaction.repository.TransactionRepository;
import com.fraudnova.transaction.repository.TransactionStatusHistoryRepository;
import com.fraudnova.transaction.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock TransactionRepository transactionRepository;
    @Mock TransactionStatusHistoryRepository historyRepository;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks TransactionService service;

    private final AuthenticatedUser alice = new AuthenticatedUser(1L, "alice@example.com", "ACC-ALICE001", Set.of("USER"));
    private final AuthenticatedUser bob = new AuthenticatedUser(2L, "bob@example.com", "ACC-BOB00002", Set.of("USER"));
    private final AuthenticatedUser analyst = new AuthenticatedUser(3L, "an@example.com", "ACC-AN000003", Set.of("FRAUD_ANALYST"));

    private CreateTransactionRequest request() {
        return new CreateTransactionRequest(new BigDecimal("2499.50"), null, " Big Bazaar ", "grocery", "IN", " Bengaluru ",
                "dev-1", Channel.WEB, "4821", null, null);
    }

    private Transaction stored(long id, long ownerId, TransactionStatus status) {
        Transaction t = new Transaction();
        t.setId(id);
        t.setTransactionId("TXN-" + id);
        t.setUserId(ownerId);
        t.setAccountId("ACC-" + ownerId);
        t.setStatus(status);
        return t;
    }

    @Test
    void createUsesTheCallersAccountAndStartsUnderAnalysis() {
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        TransactionResponse response = service.create(request(), alice);

        assertEquals("ACC-ALICE001", response.accountId());
        assertEquals(TransactionStatus.UNDER_ANALYSIS, response.status());
        assertEquals(PaymentStatus.SUCCESS, response.paymentStatus());
        assertEquals("INR", response.currency());
        assertEquals("**** 4821", response.maskedInstrument());
        assertEquals("GROCERY", response.merchantCategory());
        assertEquals("Big Bazaar", response.merchantName());
        assertTrue(response.transactionId().startsWith("TXN-"));
        verify(historyRepository).save(any(TransactionStatusHistory.class));
    }

    @Test
    void createPublishesATransactionCreatedEventKeyedByAccount() {
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });

        service.create(request(), alice);

        ArgumentCaptor<OutboundEvent> captor = ArgumentCaptor.forClass(OutboundEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        OutboundEvent event = captor.getValue();
        assertEquals("transaction.created", event.topic());
        assertEquals("ACC-ALICE001", event.key());
        TransactionCreatedEvent payload = (TransactionCreatedEvent) event.envelope().payload();
        assertEquals(new BigDecimal("2499.50"), payload.amount());
        assertEquals("IN", payload.country());
        assertNotNull(event.envelope().eventId());
    }

    @Test
    void userCannotReadSomeoneElsesTransaction() {
        when(transactionRepository.findByTransactionId("TXN-5")).thenReturn(Optional.of(stored(5, 1L, TransactionStatus.APPROVED)));
        assertThrows(ResourceNotFoundException.class, () -> service.get("TXN-5", bob));
    }

    @Test
    void ownerAndStaffCanReadATransaction() {
        Transaction t = stored(5, 1L, TransactionStatus.APPROVED);
        when(transactionRepository.findByTransactionId("TXN-5")).thenReturn(Optional.of(t));
        when(historyRepository.findByTransactionPkOrderByChangedAtAsc(5L)).thenReturn(List.of());

        assertEquals("TXN-5", service.get("TXN-5", alice).transactionId());
        assertEquals("TXN-5", service.get("TXN-5", analyst).transactionId());
    }

    @Test
    void applyDecisionMovesStatusAndRecordsHistory() {
        Transaction t = stored(5, 1L, TransactionStatus.UNDER_ANALYSIS);
        when(transactionRepository.findByTransactionId("TXN-5")).thenReturn(Optional.of(t));

        service.applyDecision("TXN-5", "BLOCK", "Rule score 90");

        assertEquals(TransactionStatus.BLOCKED, t.getStatus());
        ArgumentCaptor<TransactionStatusHistory> captor = ArgumentCaptor.forClass(TransactionStatusHistory.class);
        verify(historyRepository).save(captor.capture());
        assertEquals("UNDER_ANALYSIS", captor.getValue().getOldStatus());
        assertEquals("BLOCKED", captor.getValue().getNewStatus());
    }

    @Test
    void applyingTheSameDecisionTwiceIsANoOp() {
        Transaction t = stored(5, 1L, TransactionStatus.APPROVED);
        when(transactionRepository.findByTransactionId("TXN-5")).thenReturn(Optional.of(t));

        service.applyDecision("TXN-5", "ALLOW", "again");

        verify(transactionRepository, never()).save(any());
        verify(historyRepository, never()).save(any());
    }

    @Test
    void decisionForUnknownTransactionFails() {
        when(transactionRepository.findByTransactionId("TXN-404")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.applyDecision("TXN-404", "ALLOW", null));
    }

    @Test
    void republishStuckAnnouncesEveryStuckTransaction() {
        Transaction a = stored(1, 1L, TransactionStatus.UNDER_ANALYSIS);
        Transaction b = stored(2, 1L, TransactionStatus.UNDER_ANALYSIS);
        for (Transaction t : List.of(a, b)) {
            t.setAmount(new BigDecimal("10.00"));
            t.setCurrency("INR");
            t.setChannel(Channel.WEB);
            t.setPaymentStatus(PaymentStatus.SUCCESS);
            t.setOccurredAt(Instant.now());
        }
        when(transactionRepository.findTop50ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(any(), any())).thenReturn(List.of(a, b));

        assertEquals(2, service.republishStuck(Duration.ofMinutes(2)));
        verify(eventPublisher, times(2)).publishEvent(any(OutboundEvent.class));
    }

    @Test
    void statsComputeTheFraudDetectionRateFromAnalysedTransactionsOnly() {
        TransactionStats stats = TransactionService.buildStats(5, 80, 15, 5, new BigDecimal("1000.00"));
        assertEquals(105, stats.total());
        assertEquals(20.0, stats.fraudDetectionRate()); // (15 + 5) / 100 analysed
        assertEquals(0.0, TransactionService.buildStats(3, 0, 0, 0, BigDecimal.ZERO).fraudDetectionRate());
    }
}
