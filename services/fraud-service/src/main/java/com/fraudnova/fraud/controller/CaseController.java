package com.fraudnova.fraud.controller;

import com.fraudnova.fraud.dto.AddNoteRequest;
import com.fraudnova.fraud.dto.CaseResponse;
import com.fraudnova.fraud.dto.OpenCaseRequest;
import com.fraudnova.fraud.dto.PageResponse;
import com.fraudnova.fraud.dto.VerdictRequest;
import com.fraudnova.fraud.entity.CaseVerdict;
import com.fraudnova.fraud.security.AuthenticatedUser;
import com.fraudnova.fraud.service.CaseService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@PreAuthorize("hasAnyRole('ADMIN','FRAUD_ANALYST')")
@RestController
@RequestMapping("/api/fraud/cases")
public class CaseController {

    private final CaseService caseService;

    public CaseController(CaseService caseService) {
        this.caseService = caseService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CaseResponse open(@Valid @RequestBody OpenCaseRequest request, @AuthenticationPrincipal AuthenticatedUser me) {
        return caseService.open(request.alertId(), me.userId());
    }

    @GetMapping
    public PageResponse<CaseResponse> list(@RequestParam(required = false) CaseVerdict verdict,
                                           @RequestParam(defaultValue = "false") boolean mine,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           @AuthenticationPrincipal AuthenticatedUser me) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "openedAt"));
        return caseService.list(verdict, mine ? me.userId() : null, pageable);
    }

    @GetMapping("/{id}")
    public CaseResponse get(@PathVariable Long id) {
        return caseService.get(id);
    }

    @GetMapping("/by-alert/{alertId}")
    public CaseResponse getByAlert(@PathVariable Long alertId) {
        return caseService.getByAlert(alertId);
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseResponse addNote(@PathVariable Long id, @Valid @RequestBody AddNoteRequest request,
                                @AuthenticationPrincipal AuthenticatedUser me) {
        return caseService.addNote(id, request.note(), me.userId());
    }

    @PatchMapping("/{id}/verdict")
    public CaseResponse setVerdict(@PathVariable Long id, @Valid @RequestBody VerdictRequest request,
                                   @AuthenticationPrincipal AuthenticatedUser me) {
        return caseService.setVerdict(id, request.verdict(), request.note(), me.userId());
    }
}
