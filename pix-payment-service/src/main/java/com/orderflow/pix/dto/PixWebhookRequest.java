package com.orderflow.pix.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record PixWebhookRequest(
        @NotBlank(message = "txid is required")
        @Size(max = 35, message = "txid must be at most 35 characters")
        String txid,

        @Size(max = 32, message = "endToEndId must be at most 32 characters")
        String endToEndId,

        @NotBlank(message = "status is required")
        @Pattern(regexp = "CONFIRMED|FAILED|EXPIRED", message = "status must be CONFIRMED, FAILED, or EXPIRED")
        String status,

        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be greater than zero")
        BigDecimal amount,

        @Size(max = 120)
        String payerName,

        @Size(max = 32)
        String payerDocument,

        @Size(max = 200)
        String reason,

        Instant settledAt
) {
}
