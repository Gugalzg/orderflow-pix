package com.orderflow.orders.messaging;

import com.orderflow.orders.config.CorrelationIdFilter;
import com.orderflow.orders.dto.PaymentResultEvent;
import com.orderflow.orders.exception.ResourceNotFoundException;
import com.orderflow.orders.service.OrderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventConsumer.class);

    private final OrderService orderService;

    public PaymentEventConsumer(OrderService orderService) {
        this.orderService = orderService;
    }

    @RabbitListener(queues = "${app.messaging.payment-results-queue}")
    public void onPaymentResult(PaymentResultEvent event) {
        if (event == null || event.orderId() == null) {
            throw new AmqpRejectAndDontRequeueException("Invalid payment result event payload");
        }

        if (event.correlationId() != null && !event.correlationId().isBlank()) {
            MDC.put(CorrelationIdFilter.MDC_KEY, event.correlationId());
        }
        try {
            log.info("Consumed payment result event for orderId={} status={} txid={}",
                    event.orderId(), event.status(), event.txid());
            orderService.applyPaymentResult(event);
        } catch (ResourceNotFoundException ex) {
            log.error("Order not found for payment result event orderId={}; routing to DLQ", event.orderId(), ex);
            throw new AmqpRejectAndDontRequeueException("Order not found for payment event", ex);
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
