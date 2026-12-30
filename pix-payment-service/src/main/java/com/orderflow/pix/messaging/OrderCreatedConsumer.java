package com.orderflow.pix.messaging;

import com.orderflow.pix.config.CorrelationIdFilter;
import com.orderflow.pix.dto.CreatePixChargeRequest;
import com.orderflow.pix.dto.OrderCreatedEvent;
import com.orderflow.pix.service.PixChargeService;
import io.smallrye.reactive.messaging.annotations.Blocking;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;

@ApplicationScoped
public class OrderCreatedConsumer {

    private static final Logger LOG = Logger.getLogger(OrderCreatedConsumer.class);

    private final PixChargeService pixChargeService;

    public OrderCreatedConsumer(PixChargeService pixChargeService) {
        this.pixChargeService = pixChargeService;
    }

    @Incoming("order-created-in")
    @Blocking
    public void onOrderCreated(OrderCreatedEvent event) {
        if (event == null || event.orderId() == null || event.totalAmount() == null) {
            throw new IllegalArgumentException("Invalid order.created event payload");
        }

        if (event.correlationId() != null && !event.correlationId().isBlank()) {
            MDC.put(CorrelationIdFilter.MDC_KEY, event.correlationId());
        }
        try {
            String idempotencyKey = "order-" + event.orderId();
            LOG.infof("Consumed order.created event orderId=%d orderCode=%s amount=%s",
                    event.orderId(), event.orderCode(), event.totalAmount());

            CreatePixChargeRequest request = new CreatePixChargeRequest(
                    event.orderId(),
                    event.orderCode(),
                    event.totalAmount(),
                    event.description()
            );
            pixChargeService.createCharge(idempotencyKey, request, event.correlationId());
        } finally {
            MDC.remove(CorrelationIdFilter.MDC_KEY);
        }
    }
}
