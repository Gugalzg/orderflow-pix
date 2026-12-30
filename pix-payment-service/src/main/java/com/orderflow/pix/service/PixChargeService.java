package com.orderflow.pix.service;

import com.orderflow.pix.domain.entity.PixCharge;
import com.orderflow.pix.domain.enums.PixChargeStatus;
import com.orderflow.pix.dto.CreatePixChargeRequest;
import com.orderflow.pix.dto.PaymentResultEvent;
import com.orderflow.pix.dto.PixChargeResponse;
import com.orderflow.pix.dto.PixWebhookRequest;
import com.orderflow.pix.exception.PixBusinessException;
import com.orderflow.pix.exception.PixConflictException;
import com.orderflow.pix.exception.PixNotFoundException;
import com.orderflow.pix.messaging.PaymentResultPublisher;
import com.orderflow.pix.repository.PixChargeRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@ApplicationScoped
public class PixChargeService {

    private static final Logger LOG = Logger.getLogger(PixChargeService.class);

    private final PixChargeRepository repository;
    private final PixEmvPayloadGenerator emvGenerator;
    private final PaymentResultPublisher resultPublisher;
    private final long expirationMinutes;
    private final Counter chargesCreatedCounter;
    private final Counter settlementsConfirmedCounter;

    public PixChargeService(
            PixChargeRepository repository,
            PixEmvPayloadGenerator emvGenerator,
            PaymentResultPublisher resultPublisher,
            MeterRegistry meterRegistry,
            @ConfigProperty(name = "app.pix.expiration-minutes", defaultValue = "15") long expirationMinutes) {
        this.repository = repository;
        this.emvGenerator = emvGenerator;
        this.resultPublisher = resultPublisher;
        this.expirationMinutes = expirationMinutes;
        this.chargesCreatedCounter = Counter.builder("orderflow_pix_charges_created_total")
                .description("Total number of Pix charges generated")
                .register(meterRegistry);
        this.settlementsConfirmedCounter = Counter.builder("orderflow_pix_settlements_confirmed_total")
                .description("Total number of Pix settlements confirmed")
                .register(meterRegistry);
    }

    @Transactional
    @Retry(maxRetries = 2, delay = 150, abortOn = {PixConflictException.class, PixBusinessException.class})
    @Timeout(5000)
    public ChargeCreationResult createCharge(String idempotencyKey, CreatePixChargeRequest request, String correlationId) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new PixBusinessException("Idempotency-Key header is required");
        }
        String normalizedKey = idempotencyKey.trim();
        BigDecimal normalizedAmount = request.amount().setScale(2, RoundingMode.HALF_UP);

        Optional<PixCharge> existingOpt = repository.findByIdempotencyKey(normalizedKey);
        if (existingOpt.isPresent()) {
            PixCharge existing = existingOpt.get();
            if (!existing.getOrderId().equals(request.orderId())
                    || existing.getAmount().compareTo(normalizedAmount) != 0) {
                throw new PixConflictException(
                        "Idempotency-Key '%s' was already used for a different order or amount".formatted(normalizedKey));
            }
            LOG.infof("Returning existing Pix charge idempotently for key=%s txid=%s", normalizedKey, existing.getTxid());
            return new ChargeCreationResult(PixChargeResponse.from(existing), false);
        }

        String txid = emvGenerator.generateTxid();
        String emvPayload = emvGenerator.generateBrCode(txid, normalizedAmount);
        Instant expiresAt = Instant.now().plus(expirationMinutes, ChronoUnit.MINUTES);

        PixCharge charge = new PixCharge(
                txid,
                normalizedKey,
                request.orderId(),
                request.orderCode(),
                normalizedAmount,
                emvPayload,
                request.description(),
                correlationId,
                expiresAt
        );
        repository.persist(charge);
        chargesCreatedCounter.increment();

        LOG.infof("Created Pix charge txid=%s orderId=%d amount=%s expiresAt=%s",
                txid, charge.getOrderId(), charge.getAmount(), expiresAt);
        return new ChargeCreationResult(PixChargeResponse.from(charge), true);
    }

    public PixChargeResponse findByTxid(String txid) {
        PixCharge charge = repository.findByTxid(txid)
                .orElseThrow(() -> new PixNotFoundException("Pix charge not found for txid: " + txid));
        return PixChargeResponse.from(charge);
    }

    public PixChargeResponse findByOrderId(Long orderId) {
        PixCharge charge = repository.findLatestByOrderId(orderId)
                .orElseThrow(() -> new PixNotFoundException("Pix charge not found for orderId: " + orderId));
        return PixChargeResponse.from(charge);
    }

    public PixChargeResponse processSettlementWebhook(PixWebhookRequest webhook, String correlationId) {
        SettlementOutcome outcome = applySettlementInTransaction(webhook, correlationId);
        if (outcome.eventToPublish() != null) {
            resultPublisher.publish(outcome.eventToPublish());
        }
        return outcome.response();
    }

    @Transactional
    SettlementOutcome applySettlementInTransaction(PixWebhookRequest webhook, String correlationId) {
        PixCharge charge = repository.findByTxid(webhook.txid())
                .orElseThrow(() -> new PixNotFoundException("Pix charge not found for txid: " + webhook.txid()));

        String effectiveCorrelationId = correlationId != null ? correlationId : charge.getCorrelationId();

        if (charge.getStatus() == PixChargeStatus.CONFIRMED && "CONFIRMED".equalsIgnoreCase(webhook.status())) {
            LOG.infof("Duplicate Pix settlement webhook ignored idempotently for txid=%s", charge.getTxid());
            return new SettlementOutcome(PixChargeResponse.from(charge), null);
        }

        if (charge.getStatus() != PixChargeStatus.PENDING) {
            throw new PixBusinessException(
                    "Pix charge %s is already finalized with status %s".formatted(charge.getTxid(), charge.getStatus()));
        }

        if ("CONFIRMED".equalsIgnoreCase(webhook.status())) {
            BigDecimal settledAmount = webhook.amount().setScale(2, RoundingMode.HALF_UP);
            if (charge.getAmount().compareTo(settledAmount) != 0) {
                throw new PixBusinessException(
                        "Settled amount %s does not match expected charge amount %s".formatted(settledAmount, charge.getAmount()));
            }
            Instant settledAt = webhook.settledAt() != null ? webhook.settledAt() : Instant.now();
            if (charge.isExpiredAt(settledAt)) {
                charge.markFailed(PixChargeStatus.EXPIRED);
                PaymentResultEvent expiredEvent = new PaymentResultEvent(
                        charge.getOrderId(), charge.getOrderCode(), charge.getTxid(), null,
                        PixChargeStatus.EXPIRED.name(), charge.getAmount(),
                        "Settlement received after charge expiration", effectiveCorrelationId, Instant.now());
                return new SettlementOutcome(PixChargeResponse.from(charge), expiredEvent);
            }

            String endToEndId = (webhook.endToEndId() != null && !webhook.endToEndId().isBlank())
                    ? webhook.endToEndId().trim()
                    : emvGenerator.generateEndToEndId(settledAt);
            charge.markConfirmed(endToEndId, webhook.payerName(), maskDocument(webhook.payerDocument()), settledAt);
            settlementsConfirmedCounter.increment();

            PaymentResultEvent confirmedEvent = new PaymentResultEvent(
                    charge.getOrderId(), charge.getOrderCode(), charge.getTxid(), endToEndId,
                    PixChargeStatus.CONFIRMED.name(), charge.getAmount(),
                    null, effectiveCorrelationId, settledAt);
            LOG.infof("Confirmed Pix settlement txid=%s endToEndId=%s orderId=%d",
                    charge.getTxid(), endToEndId, charge.getOrderId());
            return new SettlementOutcome(PixChargeResponse.from(charge), confirmedEvent);
        }

        PixChargeStatus targetStatus = "EXPIRED".equalsIgnoreCase(webhook.status())
                ? PixChargeStatus.EXPIRED
                : PixChargeStatus.FAILED;
        charge.markFailed(targetStatus);

        PaymentResultEvent failedEvent = new PaymentResultEvent(
                charge.getOrderId(), charge.getOrderCode(), charge.getTxid(), null,
                targetStatus.name(), charge.getAmount(),
                webhook.reason() != null ? webhook.reason() : "Payment not settled",
                effectiveCorrelationId, Instant.now());
        LOG.infof("Marked Pix charge txid=%s as %s orderId=%d", charge.getTxid(), targetStatus, charge.getOrderId());
        return new SettlementOutcome(PixChargeResponse.from(charge), failedEvent);
    }

    static String maskDocument(String rawDocument) {
        if (rawDocument == null || rawDocument.isBlank()) {
            return null;
        }
        String digits = rawDocument.replaceAll("\\D", "");
        if (digits.length() == 11) {
            return "***." + digits.substring(3, 6) + "." + digits.substring(6, 9) + "-**";
        }
        if (digits.length() == 14) {
            return "**." + digits.substring(2, 5) + "." + digits.substring(5, 8) + "/****-**";
        }
        return "***";
    }

    public record ChargeCreationResult(PixChargeResponse response, boolean created) {
    }

    record SettlementOutcome(PixChargeResponse response, PaymentResultEvent eventToPublish) {
    }
}
