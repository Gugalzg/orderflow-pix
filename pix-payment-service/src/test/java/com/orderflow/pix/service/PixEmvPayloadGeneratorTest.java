package com.orderflow.pix.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PixEmvPayloadGeneratorTest {

    private final PixEmvPayloadGenerator generator = new PixEmvPayloadGenerator(
            "pix@orderflow.com.br", "OrderFlow Pay", "Curitiba", "12345678");

    @Test
    void shouldComputeStandardCrc16CcittVector() {
        // Standard CCITT-FALSE check value for ASCII "123456789" is 0x29B1
        assertEquals("29B1", PixEmvPayloadGenerator.computeCrc16Ccitt("123456789"));
    }

    @Test
    void shouldGenerateSpecCompliantTxidAndEndToEndId() {
        String txid = generator.generateTxid();
        assertTrue(txid.matches("^[A-Z0-9]{26,35}$"), "txid must be 26-35 alphanumeric chars");

        Instant fixed = Instant.parse("2026-12-28T10:30:00Z");
        String e2eId = generator.generateEndToEndId(fixed);
        assertEquals(32, e2eId.length());
        assertTrue(e2eId.startsWith("E12345678202612281030"));
    }

    @Test
    void shouldGenerateValidEmvBrCodeWithMatchingCrc() {
        String txid = "OFPIX123456789012345678901234567";
        String brCode = generator.generateBrCode(txid, new BigDecimal("49.90"));

        assertTrue(brCode.startsWith("000201"));
        assertTrue(brCode.contains("br.gov.bcb.pix"));
        assertTrue(brCode.contains("5303986"));
        assertTrue(brCode.contains("540549.90"));
        assertTrue(brCode.contains(txid));

        String withoutCrc = brCode.substring(0, brCode.length() - 4);
        String embeddedCrc = brCode.substring(brCode.length() - 4);
        assertEquals(PixEmvPayloadGenerator.computeCrc16Ccitt(withoutCrc), embeddedCrc);
    }
}
