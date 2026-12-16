package com.fraudnova.fraud.dto;

import com.fraudnova.fraud.entity.CaseNote;

import java.time.Instant;

public record CaseNoteResponse(Long id, Long authorId, String note, Instant createdAt) {

    public static CaseNoteResponse from(CaseNote n) {
        return new CaseNoteResponse(n.getId(), n.getAuthorId(), n.getNote(), n.getCreatedAt());
    }
}
