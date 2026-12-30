package com.orderflow.pix.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Generates BACEN-compliant Pix identifiers (txid, endToEndId) and
 * EMVCo / BR Code payloads with CRC16-CCITT checksum.
 */
@ApplicationScoped
public class PixEmvPayloadGenerator {

    private static final String ALPHANUMERIC = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
    private static final DateTimeFormatter E2E_TIME_FMT =
            DateTimeFormatter.ofPattern("yyyyMMddHHmm").withZone(ZoneOffset.UTC);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String pixKey;
    private final String merchantName;
    private final String merchantCity;
    private final String ispb;

    public PixEmvPayloadGenerator(
            @ConfigProperty(name = "app.pix.key") String pixKey,
            @ConfigProperty(name = "app.pix.merchant-name") String merchantName,
            @ConfigProperty(name = "app.pix.merchant-city") String merchantCity,
            @ConfigProperty(name = "app.pix.ispb") String ispb) {
        this.pixKey = pixKey;
        this.merchantName = sanitizeAscii(merchantName, 25);
        this.merchantCity = sanitizeAscii(merchantCity, 15);
        this.ispb = sanitizeDigits(ispb, 8);
    }

    /**
     * Generates a 32-character alphanumeric txid matching BACEN Pix bounds (26..35 chars).
     */
    public String generateTxid() {
        return "OFPIX" + randomAlphaNumeric(27);
    }

    /**
     * Generates a 32-character BACEN endToEndId: E + 8-digit ISPB + yyyyMMddHHmm (UTC) + 11 alphanumeric chars.
     */
    public String generateEndToEndId(Instant timestamp) {
        Instant effective = timestamp != null ? timestamp : Instant.now();
        return "E" + ispb + E2E_TIME_FMT.format(effective) + randomAlphaNumeric(11);
    }

    /**
     * Builds an EMVCo BR Code string with Tag 63 CRC16-CCITT (poly 0x1021, init 0xFFFF).
     */
    public String generateBrCode(String txid, BigDecimal amount) {
        String merchantAccountInfo = tlv("00", "br.gov.bcb.pix") + tlv("01", pixKey);
        String additionalData = tlv("05", txid);
        String formattedAmount = amount.setScale(2, RoundingMode.HALF_UP).toPlainString();

        String payloadWithoutCrc = tlv("00", "01")
                + tlv("26", merchantAccountInfo)
                + tlv("52", "0000")
                + tlv("53", "986")
                + tlv("54", formattedAmount)
                + tlv("58", "BR")
                + tlv("59", merchantName)
                + tlv("60", merchantCity)
                + tlv("62", additionalData)
                + "6304";

        return payloadWithoutCrc + computeCrc16Ccitt(payloadWithoutCrc);
    }

    public static String computeCrc16Ccitt(String input) {
        int crc = 0xFFFF;
        byte[] bytes = input.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            crc ^= (b & 0xFF) << 8;
            for (int bit = 0; bit < 8; bit++) {
                if ((crc & 0x8000) != 0) {
                    crc = (crc << 1) ^ 0x1021;
                } else {
                    crc <<= 1;
                }
                crc &= 0xFFFF;
            }
        }
        return String.format(Locale.ROOT, "%04X", crc);
    }

    private static String tlv(String tag, String value) {
        return tag + String.format(Locale.ROOT, "%02d", value.length()) + value;
    }

    private static String randomAlphaNumeric(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHANUMERIC.charAt(RANDOM.nextInt(ALPHANUMERIC.length())));
        }
        return sb.toString();
    }

    private static String sanitizeAscii(String value, int maxLength) {
        String normalized = Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replaceAll("[^A-Za-z0-9 ]", "")
                .trim()
                .toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            return "ORDERFLOW";
        }
        return normalized.length() > maxLength ? normalized.substring(0, maxLength) : normalized;
    }

    private static String sanitizeDigits(String value, int exactLength) {
        String digits = (value == null ? "" : value).replaceAll("\\D", "");
        if (digits.length() >= exactLength) {
            return digits.substring(0, exactLength);
        }
        return "0".repeat(exactLength - digits.length()) + digits;
    }
}
