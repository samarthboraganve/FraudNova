package com.fraudnova.transaction.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "transactions")
public class Transaction extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, length = 40, unique = true)
    private String transactionId;

    /** Owned by user-service; stored as a plain reference. */
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "account_id", nullable = false, length = 40)
    private String accountId;

    /** Synthetic token, never a real card number. */
    @Column(name = "payment_instrument_ref", nullable = false, length = 64)
    private String paymentInstrumentRef;

    @Column(name = "masked_instrument", nullable = false, length = 20)
    private String maskedInstrument;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, columnDefinition = "char(3)")
    private String currency;

    @Column(name = "merchant_name", nullable = false, length = 120)
    private String merchantName;

    @Column(name = "merchant_category", nullable = false, length = 40)
    private String merchantCategory;

    @Column(nullable = false, columnDefinition = "char(2)")
    private String country;

    @Column(nullable = false, length = 80)
    private String city;

    @Column(name = "device_id", length = 64)
    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 15)
    private PaymentStatus paymentStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status = TransactionStatus.UNDER_ANALYSIS;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
}
