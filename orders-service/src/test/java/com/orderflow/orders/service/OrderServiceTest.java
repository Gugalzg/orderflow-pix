package com.orderflow.orders.service;

import com.orderflow.orders.domain.entity.Order;
import com.orderflow.orders.domain.entity.Product;
import com.orderflow.orders.domain.entity.User;
import com.orderflow.orders.domain.enums.OrderStatus;
import com.orderflow.orders.domain.enums.UserRole;
import com.orderflow.orders.dto.CreateOrderRequest;
import com.orderflow.orders.dto.OrderCreatedEvent;
import com.orderflow.orders.dto.OrderResponse;
import com.orderflow.orders.dto.PaymentResultEvent;
import com.orderflow.orders.exception.BusinessRuleException;
import com.orderflow.orders.exception.ResourceNotFoundException;
import com.orderflow.orders.repository.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private ProductService productService;

    @Mock
    private UserService userService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    private OrderService orderService;
    private User attendant;
    private Product skewer;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, productService, userService, eventPublisher);
        attendant = new User("Ana Silva", "ana@orderflow.com", "41999990000", "hashed", UserRole.ATTENDANT);
        attendant.setId(1L);

        skewer = new Product("Picanha Skewer", "Grilled beef skewer", new BigDecimal("19.90"));
        skewer.setId(10L);
    }

    @Test
    void shouldCreateOrderConsolidatingDuplicateProductsWithExactBigDecimalTotal() {
        when(userService.getEntityByEmail("ana@orderflow.com")).thenReturn(attendant);
        when(productService.getEntityById(10L)).thenReturn(skewer);
        when(orderRepository.save(any(Order.class))).thenAnswer(invocation -> {
            Order saved = invocation.getArgument(0);
            saved.setId(100L);
            return saved;
        });

        CreateOrderRequest request = new CreateOrderRequest(5, List.of(
                new CreateOrderRequest.OrderItemRequest(10L, 2),
                new CreateOrderRequest.OrderItemRequest(10L, 1)
        ));

        OrderResponse response = orderService.createOrder("ana@orderflow.com", request);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.status()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().quantity()).isEqualTo(3);
        assertThat(response.totalAmount()).isEqualByComparingTo("59.70");

        ArgumentCaptor<OrderCreatedEvent> eventCaptor = ArgumentCaptor.forClass(OrderCreatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().orderId()).isEqualTo(100L);
        assertThat(eventCaptor.getValue().totalAmount()).isEqualByComparingTo("59.70");
    }

    @Test
    void shouldRejectInactiveProductWhenCreatingOrder() {
        skewer.setActive(false);
        when(userService.getEntityByEmail("ana@orderflow.com")).thenReturn(attendant);
        when(productService.getEntityById(10L)).thenReturn(skewer);

        CreateOrderRequest request = new CreateOrderRequest(2, List.of(
                new CreateOrderRequest.OrderItemRequest(10L, 1)
        ));

        assertThatThrownBy(() -> orderService.createOrder("ana@orderflow.com", request))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("inactive");
        verify(orderRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldRejectInvalidStatusTransition() {
        Order order = new Order(attendant, 3);
        order.setId(50L);
        when(orderRepository.findWithDetailsById(50L)).thenReturn(Optional.of(order));

        assertThatThrownBy(() -> orderService.updateStatus(50L, OrderStatus.READY))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("Invalid status transition");
    }

    @Test
    void shouldApplyConfirmedPaymentAndIgnoreDuplicateIdempotently() {
        Order order = new Order(attendant, 3);
        order.setId(50L);
        order.addItem(skewer, 2);

        when(orderRepository.findWithDetailsById(50L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        PaymentResultEvent event = new PaymentResultEvent(
                50L, order.getOrderCode(), "TXID1234567890", "E12345678202612281050ABC12345678",
                "CONFIRMED", new BigDecimal("39.80"), null, "corr-1", Instant.now());

        orderService.applyPaymentResult(event);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.PAID);
        assertThat(order.getPixTxid()).isEqualTo("TXID1234567890");
        assertThat(order.getPixEndToEndId()).isEqualTo("E12345678202612281050ABC12345678");

        // Second identical delivery must be ignored idempotently without extra save
        orderService.applyPaymentResult(event);
        verify(orderRepository).save(order);
    }

    @Test
    void shouldCancelPendingOrderWhenPaymentFails() {
        Order order = new Order(attendant, 4);
        order.setId(51L);
        when(orderRepository.findWithDetailsById(51L)).thenReturn(Optional.of(order));

        PaymentResultEvent event = new PaymentResultEvent(
                51L, order.getOrderCode(), "TXID999", null,
                "EXPIRED", new BigDecimal("19.90"), "Charge expired", "corr-2", Instant.now());

        orderService.applyPaymentResult(event);

        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(orderRepository).save(order);
    }

    @Test
    void shouldThrowNotFoundWhenOrderDoesNotExist() {
        when(orderRepository.findWithDetailsById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> orderService.findById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
