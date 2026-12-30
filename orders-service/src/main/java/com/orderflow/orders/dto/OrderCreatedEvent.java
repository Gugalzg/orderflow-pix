package com.orderflow.orders.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record OrderCreatedEvent(
        Long orderId,
        String orderCode,
        Long userId,
        BigDecimal totalAmount,
        String description,
        String correlationId,
        Instant occurredAt
) {
}
