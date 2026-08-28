package com.example.service.subscription.service;

import com.example.service.configuration.outbox.OutboxMessage;
import com.example.service.configuration.outbox.OutboxRepository;
import com.example.service.configuration.outbox.OutboxStatus;
import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.entity.SubscriptionType;
import com.example.service.subscription.repository.SubscriptionRepository;
import com.example.service.subscription.service.impl.SubscriptionServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SubscriptionServiceTest {

    private final SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
    private final OutboxRepository outboxRepository = mock(OutboxRepository.class);
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    private final SubscriptionService service =
            new SubscriptionServiceImpl(
                    subscriptionRepository,
                    outboxRepository,
                    objectMapper
            );

    @Test
    void shouldActivate() {
        UUID userId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        LocalDate activationDate = LocalDate.now();

        Subscription saved = new Subscription();
        saved.setId(subscriptionId);
        saved.setUserId(userId);
        saved.setType(SubscriptionType.PRO);
        saved.setActivationDate(activationDate);
        saved.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.empty());
        when(subscriptionRepository.save(any(Subscription.class)))
                .thenReturn(saved);

        Subscription result = service.activate(
                userId,
                SubscriptionType.PRO,
                activationDate
        );

        assertThat(result).isSameAs(saved);
        verify(subscriptionRepository).save(any(Subscription.class));
        verify(outboxRepository).save(any(OutboxMessage.class));
    }

    @Test
    void shouldRejectPastActivationDate() {
        UUID userId = UUID.randomUUID();
        LocalDate pastDate = LocalDate.now().minusDays(1);

        assertThatThrownBy(() ->
                service.activate(
                        userId,
                        SubscriptionType.BASIC,
                        pastDate
                )
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Activation date cannot be in the past");

        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(outboxRepository, never()).save(any(OutboxMessage.class));
    }

    @Test
    void shouldRejectSecondActiveSubscription() {
        UUID userId = UUID.randomUUID();

        Subscription existingSubscription = new Subscription();
        existingSubscription.setId(UUID.randomUUID());
        existingSubscription.setUserId(userId);
        existingSubscription.setType(SubscriptionType.PRO);
        existingSubscription.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.of(existingSubscription));

        assertThatThrownBy(() ->
                service.activate(
                        userId,
                        SubscriptionType.BASIC,
                        LocalDate.now()
                )
        )
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(
                        "User already has an active subscription"
                );

        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(outboxRepository, never()).save(any(OutboxMessage.class));
    }

    @Test
    void shouldDeactivate() {
        UUID userId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        LocalDate activationDate = LocalDate.now().minusDays(10);

        Subscription activeSubscription = new Subscription();
        activeSubscription.setId(subscriptionId);
        activeSubscription.setUserId(userId);
        activeSubscription.setType(SubscriptionType.PRO);
        activeSubscription.setActivationDate(activationDate);
        activeSubscription.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.of(activeSubscription));

        service.deactivate(userId, SubscriptionType.PRO);

        assertThat(activeSubscription.isActive()).isFalse();
        assertThat(activeSubscription.getDeactivationDate()).isEqualTo(LocalDate.now());
        verify(subscriptionRepository).save(activeSubscription);
        verify(outboxRepository).save(any(OutboxMessage.class));
    }

    @Test
    void shouldFailToDeactivateWhenNoActiveSubscription() {
        UUID userId = UUID.randomUUID();

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                service.deactivate(userId, SubscriptionType.PRO)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Active subscription not found");

        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(outboxRepository, never()).save(any(OutboxMessage.class));
    }

    @Test
    void shouldFailToDeactivateWhenSubscriptionTypeDoesNotMatch() {
        UUID userId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        Subscription activeSubscription = new Subscription();
        activeSubscription.setId(subscriptionId);
        activeSubscription.setUserId(userId);
        activeSubscription.setType(SubscriptionType.PRO);
        activeSubscription.setActivationDate(
                LocalDate.now().minusDays(10)
        );
        activeSubscription.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.of(activeSubscription));

        assertThatThrownBy(() ->
                service.deactivate(userId, SubscriptionType.BASIC)
        )
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Active subscription type mismatch");

        verify(subscriptionRepository, never()).save(any(Subscription.class));
        verify(outboxRepository, never()).save(any(OutboxMessage.class));
    }

    @Test
    void shouldCreateActivationOutboxMessage() {
        UUID userId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        LocalDate activationDate = LocalDate.now();

        Subscription saved = new Subscription();
        saved.setId(subscriptionId);
        saved.setUserId(userId);
        saved.setType(SubscriptionType.PRO);
        saved.setActivationDate(activationDate);
        saved.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId)).thenReturn(Optional.empty());
        when(subscriptionRepository.save(any(Subscription.class))).thenReturn(saved);

        service.activate(
                userId,
                SubscriptionType.PRO,
                activationDate
        );

        ArgumentCaptor<OutboxMessage> captor =
                ArgumentCaptor.forClass(OutboxMessage.class);

        verify(outboxRepository).save(captor.capture());
        OutboxMessage message = captor.getValue();
        assertThat(message.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(message.getPayload()).contains("\"subscriptionId\"");
        assertThat(message.getPayload()).contains("\"userId\"");
        assertThat(message.getPayload()).contains("\"ACTIVATED\"");
        assertThat(message.getCreatedAt()).isNotNull();
        assertThat(message.getRetryCount()).isZero();
    }

    @Test
    void shouldCreateDeactivationOutboxMessage() {
        UUID userId = UUID.randomUUID();
        UUID subscriptionId = UUID.randomUUID();

        LocalDate activationDate = LocalDate.now().minusDays(10);

        Subscription activeSubscription = new Subscription();
        activeSubscription.setId(subscriptionId);
        activeSubscription.setUserId(userId);
        activeSubscription.setType(SubscriptionType.PRO);
        activeSubscription.setActivationDate(activationDate);
        activeSubscription.setActive(true);

        when(subscriptionRepository.findByUserIdAndIsActiveTrue(userId))
                .thenReturn(Optional.of(activeSubscription));

        service.deactivate(userId, SubscriptionType.PRO);

        ArgumentCaptor<OutboxMessage> captor =
                ArgumentCaptor.forClass(OutboxMessage.class);

        verify(outboxRepository).save(captor.capture());
        OutboxMessage message = captor.getValue();
        assertThat(message.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(message.getPayload()).contains("\"subscriptionId\"");
        assertThat(message.getPayload()).contains("\"userId\"");
        assertThat(message.getPayload()).contains("\"DEACTIVATED\"");
        assertThat(message.getCreatedAt()).isNotNull();
        assertThat(message.getRetryCount()).isZero();
    }
}
