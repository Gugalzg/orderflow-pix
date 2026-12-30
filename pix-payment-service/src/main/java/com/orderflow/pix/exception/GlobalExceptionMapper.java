package com.orderflow.pix.exception;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class GlobalExceptionMapper {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionMapper.class);
    private static final String PROBLEM_JSON = "application/problem+json";

    @ServerExceptionMapper
    public Response handleNotFound(PixNotFoundException ex) {
        return problem(Response.Status.NOT_FOUND, "Resource Not Found", ex.getMessage(), null);
    }

    @ServerExceptionMapper
    public Response handleConflict(PixConflictException ex) {
        return problem(Response.Status.CONFLICT, "Idempotency Conflict", ex.getMessage(), null);
    }

    @ServerExceptionMapper
    public Response handleBusiness(PixBusinessException ex) {
        return problem(Response.Status.fromStatusCode(422), "Business Rule Violation", ex.getMessage(), null);
    }

    @ServerExceptionMapper
    public Response handleInvalidSignature(InvalidSignatureException ex) {
        return problem(Response.Status.UNAUTHORIZED, "Invalid Webhook Signature", ex.getMessage(), null);
    }

    @ServerExceptionMapper
    public Response handleValidation(ConstraintViolationException ex) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            String path = violation.getPropertyPath().toString();
            int lastDot = path.lastIndexOf('.');
            String field = lastDot >= 0 ? path.substring(lastDot + 1) : path;
            fieldErrors.put(field, violation.getMessage());
        }
        return problem(Response.Status.BAD_REQUEST, "Validation Failed",
                "One or more request fields are invalid", fieldErrors);
    }

    @ServerExceptionMapper
    public Response handleUnexpected(Exception ex) {
        LOG.error("Unhandled error in pix-payment-service", ex);
        return problem(Response.Status.INTERNAL_SERVER_ERROR, "Internal Server Error",
                "An unexpected error occurred. Please check logs using correlationId.", null);
    }

    private Response problem(Response.StatusType status, String title, String detail, Map<String, String> fieldErrors) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", title);
        body.put("status", status.getStatusCode());
        body.put("detail", detail);
        body.put("timestamp", Instant.now().toString());
        Object correlationId = MDC.get("correlationId");
        if (correlationId != null) {
            body.put("correlationId", correlationId.toString());
        }
        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            body.put("fieldErrors", fieldErrors);
        }
        return Response.status(status)
                .type(MediaType.valueOf(PROBLEM_JSON))
                .entity(body)
                .build();
    }
}
