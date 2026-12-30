package com.orderflow.pix.resource;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.pix.config.CorrelationIdFilter;
import com.orderflow.pix.dto.PixChargeResponse;
import com.orderflow.pix.dto.PixWebhookRequest;
import com.orderflow.pix.exception.InvalidSignatureException;
import com.orderflow.pix.exception.PixBusinessException;
import com.orderflow.pix.service.HmacSignatureVerifier;
import com.orderflow.pix.service.PixChargeService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validator;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.MDC;

import java.util.Set;

@Path("/api/v1/pix/webhooks")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@Tag(name = "Pix Webhooks", description = "HMAC-SHA256 verified Pix settlement notifications")
public class PixWebhookResource {

    private final PixChargeService pixChargeService;
    private final HmacSignatureVerifier signatureVerifier;
    private final ObjectMapper objectMapper;
    private final Validator validator;
    private final Counter invalidSignatureCounter;

    public PixWebhookResource(
            PixChargeService pixChargeService,
            HmacSignatureVerifier signatureVerifier,
            ObjectMapper objectMapper,
            Validator validator,
            MeterRegistry meterRegistry) {
        this.pixChargeService = pixChargeService;
        this.signatureVerifier = signatureVerifier;
        this.objectMapper = objectMapper;
        this.validator = validator;
        this.invalidSignatureCounter = Counter.builder("orderflow_pix_webhook_invalid_signature_total")
                .description("Total number of Pix webhook calls rejected due to invalid HMAC signature")
                .register(meterRegistry);
    }

    @POST
    @Path("/settlements")
    @Operation(summary = "Receive Pix settlement callback signed with HMAC-SHA256 in X-Pix-Signature header")
    public Response handleSettlement(
            @HeaderParam("X-Pix-Signature") String signature,
            String rawPayload) {

        if (!signatureVerifier.isValid(rawPayload, signature)) {
            invalidSignatureCounter.increment();
            throw new InvalidSignatureException("Missing or invalid X-Pix-Signature header");
        }

        PixWebhookRequest request;
        try {
            request = objectMapper.readValue(rawPayload, PixWebhookRequest.class);
        } catch (JsonProcessingException ex) {
            throw new PixBusinessException("Malformed webhook JSON payload: " + ex.getOriginalMessage());
        }

        Set<ConstraintViolation<PixWebhookRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new ConstraintViolationException(violations);
        }

        Object corrObj = MDC.get(CorrelationIdFilter.MDC_KEY);
        String correlationId = corrObj != null ? corrObj.toString() : null;
        PixChargeResponse updated = pixChargeService.processSettlementWebhook(request, correlationId);
        return Response.ok(updated).build();
    }
}
