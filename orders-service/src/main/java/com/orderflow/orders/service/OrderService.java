package com.orderflow.orders.service;

import com.orderflow.orders.config.CorrelationIdFilter;
import com.orderflow.orders.domain.entity.Order;
import com.orderflow.orders.domain.entity.Product;
import com.orderflow.orders.domain.entity.User;
import com.orderflow.orders.domain.enums.OrderStatus;
import com.orderflow.orders.dto.CreateOrderRequest;
import com.orderflow.orders.dto.OrderCreatedEvent;
import com.orderflow.orders.dto.OrderResponse;
import com.orderflow.orders.dto.PaymentResultEvent;
import com.orderflow.orders.exception.BusinessRuleException;
import com.orderflow.orders.exception.ResourceNotFoundException;
import com.orderflow.orders.repository.OrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    public OrderService(
            OrderRepository orderRepository,
            ProductService productService,
            UserService userService,
            ApplicationEventPublisher eventPublisher) {
        this.orderRepository = orderRepository;
        this.productService = productService;
        this.userService = userService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<OrderResponse> findAll(OrderStatus status, Long userId, Pageable pageable) {
        Page<Order> page;
        if (status != null && userId != null) {
            page = orderRepository.findByStatusAndUserId(status, userId, pageable);
        } else if (status != null) {
            page = orderRepository.findByStatus(status, pageable);
        } else if (userId != null) {
            page = orderRepository.findByUserId(userId, pageable);
        } else {
            page = orderRepository.findAll(pageable);
        }
        return page.map(OrderResponse::from);
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        Order order = orderRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse createOrder(String authenticatedUserEmail, CreateOrderRequest request) {
        User user = userService.getEntityByEmail(authenticatedUserEmail);
        Order order = new Order(user, request.tableNumber());

        // Consolidate duplicate product IDs in the same request to avoid duplicate rows
        Map<Long, Integer> consolidatedQuantities = new LinkedHashMap<>();
        for (CreateOrderRequest.OrderItemRequest item : request.items()) {
            consolidatedQuantities.merge(item.productId(), item.quantity(), Integer::sum);
        }

        for (Map.Entry<Long, Integer> entry : consolidatedQuantities.entrySet()) {
            Product product = productService.getEntityById(entry.getKey());
            if (!product.isActive()) {
                throw new BusinessRuleException("Product is inactive and cannot be ordered: " + product.getId());
            }
            order.addItem(product, entry.getValue());
        }

        Order saved = orderRepository.save(order);
        String correlationId = MDC.get(CorrelationIdFilter.MDC_KEY);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        OrderCreatedEvent event = new OrderCreatedEvent(
                saved.getId(),
                saved.getOrderCode(),
                user.getId(),
                saved.getTotalAmount(),
                "OrderFlow order #" + saved.getId(),
                correlationId,
                Instant.now()
        );
        eventPublisher.publishEvent(event);

        log.info("Created order id={} orderCode={} totalAmount={} items={}",
                saved.getId(), saved.getOrderCode(), saved.getTotalAmount(), saved.getItems().size());
        return OrderResponse.from(saved);
    }

    @Transactional
    public OrderResponse updateStatus(Long id, OrderStatus targetStatus) {
        Order order = orderRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order", id));

        if (!order.getStatus().canTransitionTo(targetStatus)) {
            throw new BusinessRuleException(
                    "Invalid status transition from %s to %s".formatted(order.getStatus(), targetStatus));
        }

        order.setStatus(targetStatus);
        Order saved = orderRepository.save(order);
        log.info("Updated order id={} status={}", saved.getId(), saved.getStatus());
        return OrderResponse.from(saved);
    }

    @Transactional
    public void applyPaymentResult(PaymentResultEvent event) {
        Order order = orderRepository.findWithDetailsById(event.orderId())
                .orElseThrow(() -> new ResourceNotFoundException("Order", event.orderId()));

        if ("CONFIRMED".equalsIgnoreCase(event.status())) {
            if (order.getStatus() == OrderStatus.PAID && event.txid() != null && event.txid().equals(order.getPixTxid())) {
                log.info("Duplicate payment confirmation ignored idempotently for orderId={} txid={}",
                        order.getId(), event.txid());
                return;
            }
            if (!order.getStatus().canTransitionTo(OrderStatus.PAID)) {
                log.warn("Ignoring payment confirmation for orderId={} in status={}",
                        order.getId(), order.getStatus());
                return;
            }
            order.markPaid(event.txid(), event.endToEndId());
            orderRepository.save(order);
            log.info("Order id={} marked as PAID via Pix txid={} e2eId={}",
                    order.getId(), event.txid(), event.endToEndId());
        } else if ("FAILED".equalsIgnoreCase(event.status()) || "EXPIRED".equalsIgnoreCase(event.status())) {
            if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
                order.setStatus(OrderStatus.CANCELLED);
                orderRepository.save(order);
                log.info("Order id={} cancelled due to Pix payment status={} reason={}",
                        order.getId(), event.status(), event.reason());
            } else {
                log.info("Ignoring payment failure for orderId={} already in status={}",
                        order.getId(), order.getStatus());
            }
        } else {
            log.warn("Unhandled payment result status='{}' for orderId={}", event.status(), event.orderId());
        }
    }
}
