package com.orderflow.orders;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orderflow.orders.domain.enums.OrderStatus;
import com.orderflow.orders.domain.enums.UserRole;
import com.orderflow.orders.dto.CreateOrderRequest;
import com.orderflow.orders.dto.LoginRequest;
import com.orderflow.orders.dto.OrderCreatedEvent;
import com.orderflow.orders.dto.PaymentResultEvent;
import com.orderflow.orders.dto.ProductRequest;
import com.orderflow.orders.dto.RegisterRequest;
import com.orderflow.orders.dto.UpdateOrderStatusRequest;
import com.orderflow.orders.dto.UpdateUserRequest;
import com.orderflow.orders.service.OrderService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrdersApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private OrderService orderService;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @Test
    void shouldExecuteFullOrderLifecycleWithJwtRbacAndMessaging() throws Exception {
        // 1. Unauthenticated request must fail with 401
        mockMvc.perform(get("/api/v1/orders"))
                .andExpect(status().isUnauthorized());

        // 2. Register KITCHEN user (password must never leak in response)
        RegisterRequest kitchenReq = new RegisterRequest(
                "Chef Carlos", "carlos@orderflow.com", "41988881111", "StrongPass123!", UserRole.KITCHEN);
        MvcResult kitchenRegResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(kitchenReq)))
                .andExpect(status().isCreated())
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("carlos@orderflow.com"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn();

        String kitchenToken = objectMapper.readTree(kitchenRegResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        // 3. Duplicate email returns 409 ProblemDetail
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(kitchenReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Resource Already Exists"));

        // 4. Register ATTENDANT user and test login
        RegisterRequest attendantReq = new RegisterRequest(
                "Lucas Mendes", "lucas@orderflow.com", "41988882222", "StrongPass123!", UserRole.ATTENDANT);
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(attendantReq)))
                .andExpect(status().isCreated());

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("lucas@orderflow.com", "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn();
        String attendantToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();

        // 5. RBAC: ATTENDANT cannot create product (403)
        ProductRequest productReq = new ProductRequest("Grilled Picanha", "House specialty", new BigDecimal("24.50"));
        mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isForbidden());

        // 6. KITCHEN creates product (201)
        MvcResult productResult = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(productReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(24.50))
                .andReturn();
        long productId = objectMapper.readTree(productResult.getResponse().getContentAsString()).get("id").asLong();

        // 7. ATTENDANT creates order -> persists & emits order.created after commit
        CreateOrderRequest orderReq = new CreateOrderRequest(
                12, List.of(new CreateOrderRequest.OrderItemRequest(productId, 2)));
        MvcResult orderResult = mockMvc.perform(post("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendantToken)
                        .header("X-Correlation-Id", "trace-e2e-001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(orderReq)))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-Id", "trace-e2e-001"))
                .andExpect(jsonPath("$.status").value("PENDING_PAYMENT"))
                .andExpect(jsonPath("$.totalAmount").value(49.00))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andReturn();

        JsonNode orderJson = objectMapper.readTree(orderResult.getResponse().getContentAsString());
        long orderId = orderJson.get("id").asLong();
        String orderCode = orderJson.get("orderCode").asText();

        ArgumentCaptor<OrderCreatedEvent> eventCaptor = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(rabbitTemplate).convertAndSend(eq("orderflow.events"), eq("order.created"), eventCaptor.capture());
        assertThat(eventCaptor.getValue().orderId()).isEqualTo(orderId);
        assertThat(eventCaptor.getValue().correlationId()).isEqualTo("trace-e2e-001");

        // 8. Simulate Pix payment confirmation consumed from RabbitMQ
        orderService.applyPaymentResult(new PaymentResultEvent(
                orderId, orderCode, "OFPIX2026122810500000000001", "E12345678202612281050ABCDEF12345",
                "CONFIRMED", new BigDecimal("49.00"), null, "trace-e2e-001", Instant.now()));

        // 9. KITCHEN advances PAID -> PREPARING
        mockMvc.perform(patch("/api/v1/orders/{id}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOrderStatusRequest(OrderStatus.PREPARING))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"))
                .andExpect(jsonPath("$.pixTxid").value("OFPIX2026122810500000000001"));

        // 10. Invalid transition PREPARING -> DELIVERED returns 422 ProblemDetail
        mockMvc.perform(patch("/api/v1/orders/{id}/status", orderId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateOrderStatusRequest(OrderStatus.DELIVERED))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.title").value("Business Rule Violation"));

        // 11. Filtered listing by status works with pagination
        mockMvc.perform(get("/api/v1/orders")
                        .param("status", "PREPARING")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + kitchenToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(orderId));
    }

    @Test
    void shouldReturnStructuredValidationErrors() throws Exception {
        RegisterRequest invalid = new RegisterRequest("A", "not-an-email", "123", "short", null);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Validation Failed"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void shouldManageUsersAndProductsWithAdminAndKitchenRbac() throws Exception {
        // Register ADMIN
        MvcResult adminReg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                "Admin User", "admin@orderflow.com", "41999990001", "AdminPass123!", UserRole.ADMIN))))
                .andExpect(status().isCreated())
                .andReturn();
        String adminToken = objectMapper.readTree(adminReg.getResponse().getContentAsString())
                .get("accessToken").asText();

        // Register a target user
        MvcResult targetReg = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RegisterRequest(
                                "Temp Staff", "temp@orderflow.com", "41999990002", "StaffPass123!", UserRole.ATTENDANT))))
                .andExpect(status().isCreated())
                .andReturn();
        long targetUserId = objectMapper.readTree(targetReg.getResponse().getContentAsString())
                .get("user").get("id").asLong();

        // ADMIN lists, gets, updates, and deletes user
        mockMvc.perform(get("/api/v1/users").header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(put("/api/v1/users/{id}", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateUserRequest(
                                "Updated Staff", "updated.temp@orderflow.com", "41999990003", UserRole.KITCHEN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Staff"))
                .andExpect(jsonPath("$.role").value("KITCHEN"));

        mockMvc.perform(delete("/api/v1/users/{id}", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/{id}", targetUserId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNotFound());

        // Product CRUD + soft deactivation
        MvcResult createdProd = mockMvc.perform(post("/api/v1/products")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductRequest(
                                "Garlic Bread", "Toasted bread", new BigDecimal("12.00")))))
                .andExpect(status().isCreated())
                .andReturn();
        long prodId = objectMapper.readTree(createdProd.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(put("/api/v1/products/{id}", prodId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ProductRequest(
                                "Garlic Bread Special", "Extra cheese", new BigDecimal("14.50")))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(14.50));

        mockMvc.perform(delete("/api/v1/products/{id}", prodId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/products")
                        .param("active", "false")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].active").value(false));
    }
}
