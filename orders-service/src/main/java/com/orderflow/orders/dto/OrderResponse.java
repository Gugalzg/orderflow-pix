package com.orderflow.orders.dto;

import com.orderflow.orders.domain.entity.Order;
import com.orderflow.orders.domain.entity.OrderItem;
import com.orderflow.orders.domain.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderCode,
        Long userId,
        String userName,
        Integer tableNumber,
        OrderStatus status,
        BigDecimal totalAmount,
        String pixTxid,
        String pixEndToEndId,
        List<OrderItemResponse> items,
        Instant createdAt,
        Instant updatedAt
) {
    public record OrderItemResponse(
            Long productId,
            String productName,
            Integer quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {
        public static OrderItemResponse from(OrderItem item) {
            return new OrderItemResponse(
                    item.getProduct().getId(),
                    item.getProductName(),
                    item.getQuantity(),
                    item.getUnitPrice(),
                    item.getSubtotal()
            );
        }
    }

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getUser().getId(),
                order.getUser().getName(),
                order.getTableNumber(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getPixTxid(),
                order.getPixEndToEndId(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }
}
