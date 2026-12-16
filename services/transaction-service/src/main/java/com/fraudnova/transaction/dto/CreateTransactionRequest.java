package com.fraudnova.transaction.dto;

import com.fraudnova.transaction.entity.Channel;
import com.fraudnova.transaction.entity.PaymentStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Simulated payment request. The account is NEVER taken from the body; it comes from the caller's JWT.
 * paymentStatus and occurredAt are optional simulation inputs (defaults: SUCCESS, now).
 */
public record CreateTransactionRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be at least 0.01")
        @Digits(integer = 13, fraction = 2, message = "Amount allows up to 13 digits and 2 decimals")
        BigDecimal amount,

        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO code such as INR")
        String currency,

        @NotBlank(message = "Merchant name is required")
        @Size(max = 120, message = "Merchant name must be at most 120 characters")
        String merchantName,

        @NotBlank(message = "Merchant category is required")
        @Size(max = 40, message = "Merchant category must be at most 40 characters")
        String merchantCategory,

        @NotBlank(message = "Country is required")
        @Pattern(regexp = "^[A-Z]{2}$", message = "Country must be a 2-letter ISO code such as IN")
        String country,

        @NotBlank(message = "City is required")
        @Size(max = 80, message = "City must be at most 80 characters")
        String city,

        @Size(max = 64, message = "Device id must be at most 64 characters")
        String deviceId,

        @NotNull(message = "Channel is required (WEB, MOBILE, POS or ATM)")
        Channel channel,

        @NotBlank(message = "instrumentLast4 is required")
        @Pattern(regexp = "^\\d{4}$", message = "instrumentLast4 must be exactly 4 digits")
        String instrumentLast4,

        PaymentStatus paymentStatus,

        @PastOrPresent(message = "occurredAt cannot be in the future")
        Instant occurredAt) {
}
