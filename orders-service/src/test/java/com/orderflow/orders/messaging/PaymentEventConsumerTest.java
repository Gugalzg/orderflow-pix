package com.orderflow.orders.messaging;

import com.orderflow.orders.dto.PaymentResultEvent;
import com.orderflow.orders.exception.ResourceNotFoundException;
import com.orderflow.orders.service.OrderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class PaymentEventConsumerTest {

    @Mock
    private OrderService orderService;

    @Test
    void shouldProcessValidPaymentEventAndCleanMdc() {
        PaymentEventConsumer consumer = new PaymentEventConsumer(orderService);
        PaymentResultEvent event = new PaymentResultEvent(
                1L, "code-1", "TX123", "E123", "CONFIRMED",
                new BigDecimal("25.00"), null, "corr-abc", Instant.now());

        consumer.onPaymentResult(event);

        verify(orderService).applyPaymentResult(event);
        assertThat(MDC.get("correlationId")).isNull();
    }

    @Test
    void shouldRejectNullPayloadToDlq() {
        PaymentEventConsumer consumer = new PaymentEventConsumer(orderService);

        assertThatThrownBy(() -> consumer.onPaymentResult(null))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void shouldRouteMissingOrderToDlqWithoutRequeue() {
        PaymentEventConsumer consumer = new PaymentEventConsumer(orderService);
        PaymentResultEvent event = new PaymentResultEvent(
                999L, "missing", "TX999", "E999", "CONFIRMED",
                new BigDecimal("10.00"), null, "corr-missing", Instant.now());
        doThrow(new ResourceNotFoundException("Order", 999L)).when(orderService).applyPaymentResult(event);

        assertThatThrownBy(() -> consumer.onPaymentResult(event))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThat(MDC.get("correlationId")).isNull();
    }
}
