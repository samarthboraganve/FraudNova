package com.fraudnova.transaction.service;

import com.fraudnova.transaction.dto.CreateTransactionRequest;
import com.fraudnova.transaction.dto.PageResponse;
import com.fraudnova.transaction.dto.StatusHistoryResponse;
import com.fraudnova.transaction.dto.TransactionResponse;
import com.fraudnova.transaction.dto.TransactionStats;
import com.fraudnova.transaction.entity.PaymentStatus;
import com.fraudnova.transaction.entity.Transaction;
import com.fraudnova.transaction.entity.TransactionStatus;
import com.fraudnova.transaction.entity.TransactionStatusHistory;
import com.fraudnova.transaction.event.EventEnvelope;
import com.fraudnova.transaction.event.OutboundEvent;
import com.fraudnova.transaction.event.Topics;
import com.fraudnova.transaction.event.TransactionCreatedEvent;
import com.fraudnova.transaction.exception.ResourceNotFoundException;
import com.fraudnova.transaction.repository.TransactionRepository;
import com.fraudnova.transaction.repository.TransactionSpecifications;
import com.fraudnova.transaction.repository.TransactionStatusHistoryRepository;
import com.fraudnova.transaction.security.AuthenticatedUser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class TransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionService.class);

    private final TransactionRepository transactionRepository;
    private final TransactionStatusHistoryRepository historyRepository;
    private final ApplicationEventPublisher eventPublisher;

    public TransactionService(TransactionRepository transactionRepository,
                              TransactionStatusHistoryRepository historyRepository,
                              ApplicationEventPublisher eventPublisher) {
        this.transactionRepository = transactionRepository;
        this.historyRepository = historyRepository;
        this.eventPublisher = eventPublisher;
    }

    /**
     * Saves the transaction as UNDER_ANALYSIS and announces it on Kafka (after commit).
     * The caller does not wait for fraud analysis: it gets 201 immediately and the status updates later.
     */
    @Transactional
    public TransactionResponse create(CreateTransactionRequest request, AuthenticatedUser caller) {
        Transaction t = new Transaction();
        t.setTransactionId("TXN-" + UUID.randomUUID());
        t.setUserId(caller.userId());
        t.setAccountId(caller.accountRef());                       // from the JWT, never from the request body
        t.setMaskedInstrument("**** " + request.instrumentLast4());
        t.setPaymentInstrumentRef(instrumentToken(caller.accountRef(), request.instrumentLast4()));
        t.setAmount(request.amount());
        t.setCurrency(request.currency() == null ? "INR" : request.currency());
        t.setMerchantName(request.merchantName().trim());
        t.setMerchantCategory(request.merchantCategory().trim().toUpperCase(Locale.ROOT));
        t.setCountry(request.country());
        t.setCity(request.city().trim());
        t.setDeviceId(request.deviceId() == null || request.deviceId().isBlank() ? null : request.deviceId().trim());
        t.setChannel(request.channel());
        t.setPaymentStatus(request.paymentStatus() == null ? PaymentStatus.SUCCESS : request.paymentStatus());
        t.setStatus(TransactionStatus.UNDER_ANALYSIS);
        t.setOccurredAt(request.occurredAt() == null ? Instant.now() : request.occurredAt());

        Transaction saved = transactionRepository.save(t);
        historyRepository.save(new TransactionStatusHistory(saved.getId(), null, TransactionStatus.UNDER_ANALYSIS.name(),
                "Transaction received"));
        publishCreated(saved);
        return TransactionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(String transactionId, AuthenticatedUser caller) {
        Transaction t = transactionRepository.findByTransactionId(transactionId)
                .filter(found -> caller.isStaff() || found.getUserId().equals(caller.userId()))
                .orElseThrow(() -> new ResourceNotFoundException("Transaction " + transactionId + " not found")); // 404, not 403: do not reveal existence
        List<StatusHistoryResponse> history = historyRepository.findByTransactionPkOrderByChangedAtAsc(t.getId()).stream()
                .map(StatusHistoryResponse::from).toList();
        return TransactionResponse.from(t, history);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> list(AuthenticatedUser caller, TransactionStatus status, String q,
                                                  Instant from, Instant to, Pageable pageable) {
        Long onlyUser = caller.isStaff() ? null : caller.userId();     // plain users only ever see their own
        Page<Transaction> page = transactionRepository.findAll(
                TransactionSpecifications.filter(onlyUser, status, q, from, to), pageable);
        return PageResponse.from(page, TransactionResponse::from);
    }

    @Transactional(readOnly = true)
    public TransactionStats stats() {
        long under = transactionRepository.countByStatus(TransactionStatus.UNDER_ANALYSIS);
        long approved = transactionRepository.countByStatus(TransactionStatus.APPROVED);
        long flagged = transactionRepository.countByStatus(TransactionStatus.FLAGGED);
        long blocked = transactionRepository.countByStatus(TransactionStatus.BLOCKED);
        BigDecimal sum = transactionRepository.sumAmount();
        return buildStats(under, approved, flagged, blocked, sum == null ? BigDecimal.ZERO : sum);
    }

    static TransactionStats buildStats(long under, long approved, long flagged, long blocked, BigDecimal totalAmount) {
        long analysed = approved + flagged + blocked;
        double rate = analysed == 0 ? 0.0
                : BigDecimal.valueOf((flagged + blocked) * 100.0 / analysed).setScale(2, RoundingMode.HALF_UP).doubleValue();
        return new TransactionStats(under + analysed, totalAmount, under, approved, flagged, blocked, rate);
    }

    /** Applies a fraud decision. Idempotent: re-delivering the same decision changes nothing. */
    @Transactional
    public void applyDecision(String transactionId, String decision, String reason) {
        TransactionStatus newStatus = TransactionStatus.fromDecision(decision);
        Transaction t = transactionRepository.findByTransactionId(transactionId)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction " + transactionId + " not found"));
        if (t.getStatus() == newStatus) {
            return;
        }
        TransactionStatus old = t.getStatus();
        t.setStatus(newStatus);
        transactionRepository.save(t);
        historyRepository.save(new TransactionStatusHistory(t.getId(), old.name(), newStatus.name(), reason));
        log.info("Transaction {} moved {} -> {}", transactionId, old, newStatus);
    }

    /** Re-announces transactions that never received a fraud decision. Fraud-service ignores duplicates safely. */
    @Transactional(readOnly = true)
    public int republishStuck(Duration minAge) {
        List<Transaction> stuck = transactionRepository.findTop50ByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                TransactionStatus.UNDER_ANALYSIS, Instant.now().minus(minAge));
        stuck.forEach(this::publishCreated);
        return stuck.size();
    }

    private void publishCreated(Transaction t) {
        TransactionCreatedEvent payload = new TransactionCreatedEvent(t.getTransactionId(), t.getAccountId(), t.getAmount(),
                t.getCurrency(), t.getMerchantCategory(), t.getCountry(), t.getCity(), t.getDeviceId(),
                t.getChannel().name(), t.getPaymentStatus().name(), t.getOccurredAt());
        // key = accountId: all events of one account land on one partition, in order (needed for velocity rules)
        eventPublisher.publishEvent(new OutboundEvent(Topics.TRANSACTION_CREATED, t.getAccountId(),
                EventEnvelope.of("TransactionCreated", payload)));
    }

    private static String instrumentToken(String accountRef, String last4) {
        UUID uuid = UUID.nameUUIDFromBytes((accountRef + ":" + last4).getBytes(StandardCharsets.UTF_8));
        return "pi_" + uuid.toString().replace("-", "").substring(0, 24);
    }
}
