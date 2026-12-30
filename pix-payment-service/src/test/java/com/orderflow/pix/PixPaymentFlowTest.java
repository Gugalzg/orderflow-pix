package com.orderflow.pix;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.pix.dto.CreatePixChargeRequest;
import com.orderflow.pix.dto.OrderCreatedEvent;
import com.orderflow.pix.dto.PaymentResultEvent;
import com.orderflow.pix.dto.PixWebhookRequest;
import com.orderflow.pix.service.HmacSignatureVerifier;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.smallrye.reactive.messaging.memory.InMemoryConnector;
import io.smallrye.reactive.messaging.memory.InMemorySink;
import io.smallrye.reactive.messaging.memory.InMemorySource;
import jakarta.enterprise.inject.Any;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@QuarkusTest
@QuarkusTestResource(InMemoryMessagingTestResource.class)
class PixPaymentFlowTest {

    @Inject
    @Any
    InMemoryConnector connector;

    @Inject
    HmacSignatureVerifier signatureVerifier;

    @Inject
    ObjectMapper objectMapper;

    private InMemorySource<OrderCreatedEvent> orderCreatedSource;
    private InMemorySink<PaymentResultEvent> paymentResultsSink;

    @BeforeEach
    void setUpChannels() {
        orderCreatedSource = connector.source("order-created-in");
        paymentResultsSink = connector.sink("payment-results-out");
        paymentResultsSink.clear();
    }

    @Test
    void shouldCreateChargeIdempotentlyAndDetectConflicts() {
        CreatePixChargeRequest request = new CreatePixChargeRequest(
                101L, "order-code-101", new BigDecimal("75.50"), "Table 4 order");

        // First call -> 201 Created
        String txid = given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", "idem-order-101")
                .header("X-Correlation-Id", "corr-pix-101")
                .body(request)
                .when()
                .post("/api/v1/pix/charges")
                .then()
                .statusCode(201)
                .header("X-Correlation-Id", equalTo("corr-pix-101"))
                .body("status", equalTo("PENDING"))
                .body("emvPayload", containsString("br.gov.bcb.pix"))
                .extract()
                .path("txid");

        // Exact retry with same Idempotency-Key -> 200 OK with same txid
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", "idem-order-101")
                .body(request)
                .when()
                .post("/api/v1/pix/charges")
                .then()
                .statusCode(200)
                .body("txid", equalTo(txid));

        // Same Idempotency-Key with mismatched amount -> 409 Conflict
        CreatePixChargeRequest conflicting = new CreatePixChargeRequest(
                101L, "order-code-101", new BigDecimal("99.90"), "Tampered amount");
        given()
                .contentType(ContentType.JSON)
                .header("Idempotency-Key", "idem-order-101")
                .body(conflicting)
                .when()
                .post("/api/v1/pix/charges")
                .then()
                .statusCode(409)
                .body("title", equalTo("Idempotency Conflict"));
    }

    @Test
    void shouldConsumeOrderCreatedEventSettleViaSignedWebhookAndPublishResult() throws Exception {
        OrderCreatedEvent event = new OrderCreatedEvent(
                202L, "order-code-202", 5L, new BigDecimal("49.00"),
                "OrderFlow order #202", "corr-e2e-202", Instant.now());

        // Deliver event twice to prove consumer idempotency
        orderCreatedSource.send(event);
        orderCreatedSource.send(event);

        // Wait briefly for async @Blocking consumer persistence
        String txid = awaitChargeTxid(202L);
        assertNotNull(txid);

        // Unsigned webhook must be rejected with 401
        PixWebhookRequest webhook = new PixWebhookRequest(
                txid, null, "CONFIRMED", new BigDecimal("49.00"),
                "Joao Ferreira", "123.456.789-01", null, Instant.now());
        String rawWebhookJson = objectMapper.writeValueAsString(webhook);

        given()
                .contentType(ContentType.JSON)
                .body(rawWebhookJson)
                .when()
                .post("/api/v1/pix/webhooks/settlements")
                .then()
                .statusCode(401)
                .body("title", equalTo("Invalid Webhook Signature"));

        // Properly signed HMAC-SHA256 webhook settles charge and emits payment.confirmed
        String validSignature = "sha256=" + signatureVerifier.sign(rawWebhookJson);
        String endToEndId = given()
                .contentType(ContentType.JSON)
                .header("X-Pix-Signature", validSignature)
                .header("X-Correlation-Id", "corr-e2e-202")
                .body(rawWebhookJson)
                .when()
                .post("/api/v1/pix/webhooks/settlements")
                .then()
                .statusCode(200)
                .body("status", equalTo("CONFIRMED"))
                .body("endToEndId", notNullValue())
                .extract()
                .path("endToEndId");

        assertTrue(endToEndId.startsWith("E12345678"));
        assertEquals(32, endToEndId.length());

        // Verify payment.confirmed event was emitted to messaging channel
        List<PaymentResultEvent> emitted = paymentResultsSink.received().stream()
                .map(msg -> msg.getPayload())
                .toList();
        assertEquals(1, emitted.size());
        assertEquals(202L, emitted.getFirst().orderId());
        assertEquals("CONFIRMED", emitted.getFirst().status());
        assertEquals(txid, emitted.getFirst().txid());
        assertEquals(endToEndId, emitted.getFirst().endToEndId());

        // Duplicate webhook delivery must be ignored idempotently without re-emitting
        given()
                .contentType(ContentType.JSON)
                .header("X-Pix-Signature", validSignature)
                .body(rawWebhookJson)
                .when()
                .post("/api/v1/pix/webhooks/settlements")
                .then()
                .statusCode(200)
                .body("status", equalTo("CONFIRMED"));

        assertEquals(1, paymentResultsSink.received().size());
    }

    @Test
    void shouldExposeHealthAndPrometheusMetrics() {
        given()
                .when()
                .get("/q/health/ready")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"));

        given()
                .when()
                .get("/q/metrics")
                .then()
                .statusCode(200)
                .body(containsString("orderflow_pix_charges_created_total"));
    }

    private String awaitChargeTxid(Long orderId) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            var response = given().when().get("/api/v1/pix/charges/order/" + orderId);
            if (response.statusCode() == 200) {
                return response.path("txid");
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Timed out waiting for Pix charge creation for orderId=" + orderId);
    }
}
