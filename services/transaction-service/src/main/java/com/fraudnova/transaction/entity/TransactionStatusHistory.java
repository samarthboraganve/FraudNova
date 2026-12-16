package com.fraudnova.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transaction_status_history")
public class TransactionStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_pk", nullable = false)
    private Long transactionPk;

    @Column(name = "old_status", length = 20)
    private String oldStatus;

    @Column(name = "new_status", nullable = false, length = 20)
    private String newStatus;

    @Column(length = 255)
    private String reason;

    @Column(name = "changed_at", nullable = false, updatable = false)
    private Instant changedAt;

    public TransactionStatusHistory(Long transactionPk, String oldStatus, String newStatus, String reason) {
        this.transactionPk = transactionPk;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.reason = reason == null ? null : reason.substring(0, Math.min(reason.length(), 255));
    }

    @PrePersist
    void onCreate() {
        this.changedAt = Instant.now();
    }
}
