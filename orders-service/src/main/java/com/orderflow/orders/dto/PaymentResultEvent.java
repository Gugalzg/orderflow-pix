package com.orderflow.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentResultEvent(
        Long orderId,
        String orderCode,
        String txid,
        String endToEndId,
        String status,
        BigDecimal amount,
        String reason,
        String correlationId,
        Instant processedAt
) {
}
