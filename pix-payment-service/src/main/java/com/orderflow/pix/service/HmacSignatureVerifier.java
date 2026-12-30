package com.orderflow.pix.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Verifies Pix webhook payloads using HMAC-SHA256 with constant-time comparison.
 */
@ApplicationScoped
public class HmacSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secretBytes;

    public HmacSignatureVerifier(@ConfigProperty(name = "app.pix.webhook-secret") String webhookSecret) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new IllegalArgumentException("Webhook secret must be configured");
        }
        this.secretBytes = webhookSecret.getBytes(StandardCharsets.UTF_8);
    }

    public String sign(String payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, ALGORITHM));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to calculate HMAC-SHA256 signature", ex);
        }
    }

    public boolean isValid(String payload, String providedSignature) {
        if (payload == null || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String normalized = providedSignature.startsWith("sha256=")
                ? providedSignature.substring("sha256=".length()).trim()
                : providedSignature.trim();
        String expected = sign(payload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                normalized.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }
}
