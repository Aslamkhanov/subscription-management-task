package com.example.service.configuration.rabbit;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "subscription-events-exchange";
    public static final String EVENTS_QUEUE = "cache-service-events-queue";
    public static final String INVOICE_CREATED_ROUTING_KEY = "invoice.created";
    public static final String SUBSCRIPTION_ACTIVATED_ROUTING_KEY = "subscription.activated";
    public static final String SUBSCRIPTION_DEACTIVATED_ROUTING_KEY = "subscription.deactivated";

    public static final String DLX = "subscription-events-dlx";
    public static final String DLQ = "subscription-events-dlq";
    public static final String DLQ_ROUTING_KEY = "subscription.dlq";

    @Bean
    public DirectExchange subscriptionEventsExchange() {
        return new DirectExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue subscriptionEventsQueue() {
        return QueueBuilder
                .durable(EVENTS_QUEUE)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Binding invoiceCreatedBinding() {
        return BindingBuilder
                .bind(subscriptionEventsQueue())
                .to(subscriptionEventsExchange())
                .with(INVOICE_CREATED_ROUTING_KEY);
    }

    @Bean
    public Binding subscriptionActivatedBinding() {
        return BindingBuilder
                .bind(subscriptionEventsQueue())
                .to(subscriptionEventsExchange())
                .with(SUBSCRIPTION_ACTIVATED_ROUTING_KEY);
    }

    @Bean
    public Binding subscriptionDeactivatedBinding() {
        return BindingBuilder
                .bind(subscriptionEventsQueue())
                .to(subscriptionEventsExchange())
                .with(SUBSCRIPTION_DEACTIVATED_ROUTING_KEY);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder
                .durable(DLQ)
                .build();
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder
                .bind(deadLetterQueue())
                .to(deadLetterExchange())
                .with(DLQ_ROUTING_KEY);
    }
}
