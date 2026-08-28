package com.example.service.cache.listener;

import com.example.service.configuration.event.InvoiceCreatedEvent;
import com.example.service.configuration.event.SubscriptionActivatedEvent;
import com.example.service.configuration.event.SubscriptionDeactivatedEvent;
import com.example.service.configuration.rabbit.RabbitConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@RequiredArgsConstructor
@Component
public class InvoiceEventListener {

    public static final String INVOICE_CREATED_ROUTING_KEY = "invoice.created";
    public static final String SUBSCRIPTION_ACTIVATED_ROUTING_KEY = "subscription.activated";
    public static final String SUBSCRIPTION_DEACTIVATED_ROUTING_KEY = "subscription.deactivated";
    private static final String ACTIVE_SUBSCRIPTION_KEY = "user:active-subscription:%s";
    private static final String INVOICE_KEY = "invoice:%s";
    private static final String USER_INVOICES_KEY = "user:invoices:%s";
    private final ObjectMapper objectMapper;
    private final RedisTemplate<String, String> redisTemplate;

    @RabbitListener(queues = RabbitConfig.EVENTS_QUEUE)
    public void handleEvent(
            String payload,
            @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey
    ) {
        log.info("Получено событие из RabbitMQ: routingKey={}", routingKey);
        try {
            switch (routingKey) {
                case INVOICE_CREATED_ROUTING_KEY -> handleInvoiceCreated(payload);
                case SUBSCRIPTION_ACTIVATED_ROUTING_KEY -> handleSubscriptionActivated(payload);
                case SUBSCRIPTION_DEACTIVATED_ROUTING_KEY -> handleSubscriptionDeactivated(payload);
                default -> throw new IllegalArgumentException("Неподдерживаемый routing key: " + routingKey);
            }
        } catch (JacksonException e) {
            log.error("Ошибка обработки события. routingKey={}, payload={}", routingKey, payload, e);
            throw new RuntimeException("Ошибка парсинга сообщения", e);
        } catch (DataAccessException e) {
            log.error("Ошибка Redis при обновлении кэша. routingKey={}, payload={}", routingKey, payload, e);
            throw e;
        }
    }

    private void handleInvoiceCreated(String payload) throws JacksonException {

        InvoiceCreatedEvent event = objectMapper.readValue(payload, InvoiceCreatedEvent.class);
        String invoiceKey = INVOICE_KEY.formatted(event.invoiceId().toString());
        String userInvoicesKey = USER_INVOICES_KEY.formatted(event.userId().toString());
        String invoiceJson = objectMapper.writeValueAsString(event);
        redisTemplate.opsForValue().set(
                invoiceKey,
                invoiceJson);

        double score = event.createdAt().toEpochMilli();
        redisTemplate.opsForZSet().add(
                userInvoicesKey,
                event.invoiceId().toString(),
                score);

        log.info("Счет сохранен в кэш: userId={}, invoiceId={}", event.userId(), event.invoiceId());
    }

    private void handleSubscriptionActivated(String payload) throws JacksonException {
        SubscriptionActivatedEvent event = objectMapper.readValue(payload, SubscriptionActivatedEvent.class);

        String key = ACTIVE_SUBSCRIPTION_KEY.formatted(event.userId().toString());
        String json = objectMapper.writeValueAsString(event);

        redisTemplate.opsForValue().set(key, json);
        log.info("Активная подписка сохранена в кэш: userId={}, type={}", event.userId(), event.subscriptionType());
    }

    private void handleSubscriptionDeactivated(String payload) throws JacksonException {
        SubscriptionDeactivatedEvent event = objectMapper.readValue(payload, SubscriptionDeactivatedEvent.class);

        String key = ACTIVE_SUBSCRIPTION_KEY.formatted(event.userId().toString());

        redisTemplate.delete(key);
        log.info("Активная подписка удалена из кэша: userId={}", event.userId());
    }
}
