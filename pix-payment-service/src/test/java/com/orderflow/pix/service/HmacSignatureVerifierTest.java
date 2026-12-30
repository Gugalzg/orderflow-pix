package com.orderflow.pix.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacSignatureVerifierTest {

    private final HmacSignatureVerifier verifier = new HmacSignatureVerifier("super-secret-webhook-key");

    @Test
    void shouldValidateRawAndPrefixedHmacSignatures() {
        String payload = "{\"txid\":\"OFPIX123\",\"status\":\"CONFIRMED\",\"amount\":49.90}";
        String signature = verifier.sign(payload);

        assertTrue(verifier.isValid(payload, signature));
        assertTrue(verifier.isValid(payload, "sha256=" + signature));
        assertFalse(verifier.isValid(payload + " ", signature));
        assertFalse(verifier.isValid(payload, "invalid-signature"));
        assertFalse(verifier.isValid(payload, null));
    }
}
