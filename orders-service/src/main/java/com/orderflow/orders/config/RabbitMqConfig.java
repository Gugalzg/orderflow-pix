package com.orderflow.orders.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Value("${app.messaging.exchange}")
    private String eventsExchange;

    @Value("${app.messaging.dlx}")
    private String deadLetterExchange;

    @Value("${app.messaging.payment-results-queue}")
    private String paymentResultsQueue;

    @Value("${app.messaging.payment-results-dlq}")
    private String paymentResultsDlq;

    @Value("${app.messaging.payment-confirmed-routing-key}")
    private String paymentConfirmedRoutingKey;

    @Value("${app.messaging.payment-failed-routing-key}")
    private String paymentFailedRoutingKey;

    @Bean
    public TopicExchange orderflowEventsExchange() {
        return new TopicExchange(eventsExchange, true, false);
    }

    @Bean
    public DirectExchange orderflowDeadLetterExchange() {
        return new DirectExchange(deadLetterExchange, true, false);
    }

    @Bean
    public Queue paymentResultsQueue() {
        return QueueBuilder.durable(paymentResultsQueue)
                .deadLetterExchange(deadLetterExchange)
                .deadLetterRoutingKey(paymentResultsDlq)
                .build();
    }

    @Bean
    public Queue paymentResultsDlq() {
        return QueueBuilder.durable(paymentResultsDlq).build();
    }

    @Bean
    public Binding paymentConfirmedBinding(Queue paymentResultsQueue, TopicExchange orderflowEventsExchange) {
        return BindingBuilder.bind(paymentResultsQueue)
                .to(orderflowEventsExchange)
                .with(paymentConfirmedRoutingKey);
    }

    @Bean
    public Binding paymentFailedBinding(Queue paymentResultsQueue, TopicExchange orderflowEventsExchange) {
        return BindingBuilder.bind(paymentResultsQueue)
                .to(orderflowEventsExchange)
                .with(paymentFailedRoutingKey);
    }

    @Bean
    public Binding paymentResultsDlqBinding(Queue paymentResultsDlq, DirectExchange orderflowDeadLetterExchange) {
        return BindingBuilder.bind(paymentResultsDlq)
                .to(orderflowDeadLetterExchange)
                .with(this.paymentResultsDlq);
    }

    @Bean
    public MessageConverter jackson2JsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
