package com.orderflow.pix.messaging;

import com.orderflow.pix.dto.PaymentResultEvent;
import io.smallrye.reactive.messaging.rabbitmq.OutgoingRabbitMQMetadata;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.eclipse.microprofile.faulttolerance.Retry;
import org.eclipse.microprofile.faulttolerance.Timeout;
import org.eclipse.microprofile.reactive.messaging.Channel;
import org.eclipse.microprofile.reactive.messaging.Emitter;
import org.eclipse.microprofile.reactive.messaging.Message;
import org.eclipse.microprofile.reactive.messaging.Metadata;
import org.jboss.logging.Logger;

@ApplicationScoped
public class PaymentResultPublisher {

    private static final Logger LOG = Logger.getLogger(PaymentResultPublisher.class);

    private final Emitter<PaymentResultEvent> emitter;

    @Inject
    public PaymentResultPublisher(@Channel("payment-results-out") Emitter<PaymentResultEvent> emitter) {
        this.emitter = emitter;
    }

    @Retry(maxRetries = 3, delay = 200)
    @Timeout(5000)
    public void publish(PaymentResultEvent event) {
        String routingKey = "CONFIRMED".equalsIgnoreCase(event.status())
                ? "payment.confirmed"
                : "payment.failed";

        OutgoingRabbitMQMetadata metadata = OutgoingRabbitMQMetadata.builder()
                .withRoutingKey(routingKey)
                .withContentType("application/json")
                .build();

        LOG.infof("Publishing %s event for orderId=%d txid=%s", routingKey, event.orderId(), event.txid());
        emitter.send(Message.of(event, Metadata.of(metadata)));
    }
}
