package com.fraudnova.transaction.controller;

import com.fraudnova.transaction.dto.CreateTransactionRequest;
import com.fraudnova.transaction.dto.PageResponse;
import com.fraudnova.transaction.dto.TransactionResponse;
import com.fraudnova.transaction.dto.TransactionStats;
import com.fraudnova.transaction.entity.TransactionStatus;
import com.fraudnova.transaction.security.AuthenticatedUser;
import com.fraudnova.transaction.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('USER','ADMIN')")
    public TransactionResponse create(@Valid @RequestBody CreateTransactionRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser caller) {
        return transactionService.create(request, caller);
    }

    @GetMapping
    public PageResponse<TransactionResponse> list(
            @AuthenticationPrincipal AuthenticatedUser caller,
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        return transactionService.list(caller, status, q, from, to, pageable);
    }

    @GetMapping("/stats")
    @PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
    public TransactionStats stats() {
        return transactionService.stats();
    }

    @GetMapping("/{transactionId}")
    public TransactionResponse get(@PathVariable String transactionId, @AuthenticationPrincipal AuthenticatedUser caller) {
        return transactionService.get(transactionId, caller);
    }
}
