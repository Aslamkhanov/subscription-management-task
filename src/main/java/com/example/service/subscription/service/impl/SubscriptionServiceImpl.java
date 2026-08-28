package com.example.service.subscription.service.impl;

import com.example.service.configuration.outbox.OutboxMessage;
import com.example.service.configuration.outbox.OutboxRepository;
import com.example.service.configuration.outbox.OutboxStatus;
import com.example.service.configuration.rabbit.RabbitConfig;
import com.example.service.subscription.dto.SubscriptionEventDTO;
import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.entity.SubscriptionType;
import com.example.service.subscription.repository.SubscriptionRepository;
import com.example.service.subscription.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    @SneakyThrows
    public Subscription activate(UUID userId, SubscriptionType type, LocalDate activationDate) {
        if (activationDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Activation date cannot be in the past");
        }

        subscriptionRepository.findByUserIdAndIsActiveTrue(userId)
                .ifPresent(sub -> {
                    throw new IllegalStateException("User already has an active subscription: " + sub.getType());
                });

        Subscription subscription = new Subscription();
        subscription.setUserId(userId);
        subscription.setType(type);
        subscription.setActivationDate(activationDate);
        subscription.setActive(true);

        Subscription savedSubscription = subscriptionRepository.save(subscription);

        SubscriptionEventDTO eventDto = new SubscriptionEventDTO(
                savedSubscription.getId(),
                savedSubscription.getUserId(),
                savedSubscription.getType(),
                "ACTIVATED",
                savedSubscription.getActivationDate(),
                null
        );

        OutboxMessage outboxMessage = OutboxMessage.builder()
                .exchange(RabbitConfig.EXCHANGE)
                .routingKey(RabbitConfig.SUBSCRIPTION_ACTIVATED_ROUTING_KEY)
                .payload(objectMapper.writeValueAsString(eventDto))
                .status(OutboxStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .retryCount(0)
                .build();

        outboxRepository.save(outboxMessage);

        return savedSubscription;
    }

    @Override
    @Transactional
    @SneakyThrows
    public void deactivate(UUID userId, SubscriptionType type) {
        Subscription activeSub = subscriptionRepository.findByUserIdAndIsActiveTrue(userId)
                .orElseThrow(() -> new IllegalArgumentException("Active subscription not found"));

        if (!activeSub.getType().equals(type)) {
            throw new IllegalArgumentException("Active subscription type mismatch");
        }

        activeSub.setActive(false);
        activeSub.setDeactivationDate(LocalDate.now());
        subscriptionRepository.save(activeSub);

        SubscriptionEventDTO eventDto = new SubscriptionEventDTO(
                activeSub.getId(),
                userId,
                type,
                "DEACTIVATED",
                activeSub.getActivationDate(),
                activeSub.getDeactivationDate()
        );

        OutboxMessage outboxMessage = OutboxMessage.builder()
                .exchange(RabbitConfig.EXCHANGE)
                .routingKey(RabbitConfig.SUBSCRIPTION_DEACTIVATED_ROUTING_KEY)
                .payload(objectMapper.writeValueAsString(eventDto))
                .status(OutboxStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .retryCount(0)
                .build();

        outboxRepository.save(outboxMessage);
    }
}

