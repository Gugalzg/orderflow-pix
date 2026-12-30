package com.orderflow.pix.domain.entity;

import com.orderflow.pix.domain.enums.PixChargeStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "tb_pix_charges")
public class PixCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 35)
    private String txid;

    @Column(name = "end_to_end_id", unique = true, length = 32)
    private String endToEndId;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 100)
    private String idempotencyKey;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_code", nullable = false, length = 36)
    private String orderCode;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PixChargeStatus status;

    @Column(name = "emv_payload", nullable = false, length = 512)
    private String emvPayload;

    @Column(name = "payer_name", length = 120)
    private String payerName;

    @Column(name = "payer_document_masked", length = 32)
    private String payerDocumentMasked;

    @Column(length = 140)
    private String description;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private Long version = 0L;

    protected PixCharge() {
    }

    public PixCharge(
            String txid,
            String idempotencyKey,
            Long orderId,
            String orderCode,
            BigDecimal amount,
            String emvPayload,
            String description,
            String correlationId,
            Instant expiresAt) {
        this.txid = txid;
        this.idempotencyKey = idempotencyKey;
        this.orderId = orderId;
        this.orderCode = orderCode;
        this.amount = amount.setScale(2, RoundingMode.HALF_UP);
        this.status = PixChargeStatus.PENDING;
        this.emvPayload = emvPayload;
        this.description = description;
        this.correlationId = correlationId;
        this.expiresAt = expiresAt;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void markConfirmed(String endToEndId, String payerName, String payerDocumentMasked, Instant paidAt) {
        this.status = PixChargeStatus.CONFIRMED;
        this.endToEndId = endToEndId;
        this.payerName = payerName;
        this.payerDocumentMasked = payerDocumentMasked;
        this.paidAt = paidAt != null ? paidAt : Instant.now();
        this.updatedAt = Instant.now();
    }

    public void markFailed(PixChargeStatus failureStatus) {
        this.status = failureStatus;
        this.updatedAt = Instant.now();
    }

    public boolean isExpiredAt(Instant reference) {
        return this.expiresAt != null && reference.isAfter(this.expiresAt);
    }

    public Long getId() {
        return id;
    }

    public String getTxid() {
        return txid;
    }

    public String getEndToEndId() {
        return endToEndId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Long getOrderId() {
        return orderId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PixChargeStatus getStatus() {
        return status;
    }

    public String getEmvPayload() {
        return emvPayload;
    }

    public String getPayerName() {
        return payerName;
    }

    public String getPayerDocumentMasked() {
        return payerDocumentMasked;
    }

    public String getDescription() {
        return description;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PixCharge that)) {
            return false;
        }
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
