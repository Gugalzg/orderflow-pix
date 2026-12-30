package com.orderflow.pix.dto;

import com.orderflow.pix.domain.entity.PixCharge;
import com.orderflow.pix.domain.enums.PixChargeStatus;

import java.math.BigDecimal;
import java.time.Instant;

public record PixChargeResponse(
        Long id,
        String txid,
        String endToEndId,
        String idempotencyKey,
        Long orderId,
        String orderCode,
        BigDecimal amount,
        PixChargeStatus status,
        String emvPayload,
        String description,
        Instant expiresAt,
        Instant paidAt,
        Instant createdAt
) {
    public static PixChargeResponse from(PixCharge charge) {
        return new PixChargeResponse(
                charge.getId(),
                charge.getTxid(),
                charge.getEndToEndId(),
                charge.getIdempotencyKey(),
                charge.getOrderId(),
                charge.getOrderCode(),
                charge.getAmount(),
                charge.getStatus(),
                charge.getEmvPayload(),
                charge.getDescription(),
                charge.getExpiresAt(),
                charge.getPaidAt(),
                charge.getCreatedAt()
        );
    }
}
