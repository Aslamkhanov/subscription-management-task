package com.example.service.subscription.service;

import com.example.service.configuration.outbox.OutboxMessage;
import com.example.service.configuration.outbox.OutboxRepository;
import com.example.service.configuration.outbox.OutboxStatus;
import com.example.service.subscription.entity.Invoice;
import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.entity.SubscriptionType;
import com.example.service.subscription.repository.InvoiceRepository;
import com.example.service.subscription.repository.SubscriptionRepository;
import com.example.service.subscription.service.impl.BillingServiceImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BillingServiceTest {

    private final InvoiceRepository invoiceRepository = mock(InvoiceRepository.class);
    private final SubscriptionRepository subscriptionRepository = mock(SubscriptionRepository.class);
    private final OutboxRepository outboxRepository = mock(OutboxRepository.class);
    private final ObjectMapper objectMapper = JsonMapper.builder()
            .build();

    private final BillingService service =
            new BillingServiceImpl(
                    invoiceRepository,
                    subscriptionRepository,
                    outboxRepository,
                    objectMapper
            );

    @Test
    void shouldCreateFirstInvoiceOnBillingDate() {
        LocalDate billingDate = LocalDate.of(2026, 4, 29);

        UUID subscriptionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Subscription subscription = subscription(
                subscriptionId,
                userId,
                SubscriptionType.PRO,
                billingDate
        );

        when(subscriptionRepository.findAllActiveForBillingToday())
                .thenReturn(List.of(subscription));
        when(invoiceRepository.findSubscriptionIdsWithInvoiceForDate(
                any(),
                eq(billingDate)
        )).thenReturn(Set.of());
        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> {
                    Invoice invoice = invocation.getArgument(0);

                    if (invoice.getId() == null) {
                        invoice.setId(UUID.randomUUID());
                    }
                    return invoice;
                });

        service.createInvoices(billingDate);
        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);

        verify(invoiceRepository).save(invoiceCaptor.capture());
        Invoice invoice = invoiceCaptor.getValue();

        assertThat(invoice.getUserId()).isEqualTo(userId);
        assertThat(invoice.getSubscription()).isEqualTo(subscription);
        assertThat(invoice.getSubscriptionType()).isEqualTo(SubscriptionType.PRO);
        assertThat(invoice.getBillingDate()).isEqualTo(billingDate);
        assertThat(invoice.getCreatedAt()).isNotNull();
        assertThat(invoice.getAmount()).isEqualByComparingTo(SubscriptionType.PRO.getPrice());
        verifyOutboxMessageCreated();
    }

    @Test
    void shouldCreateNextInvoiceWhenLastInvoiceHasDifferentBillingDate() {
        LocalDate lastBillingDate = LocalDate.of(2026, 4, 29);
        LocalDate nextBillingDate = LocalDate.of(2026, 5, 29);

        UUID subscriptionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Subscription subscription = subscription(
                subscriptionId,
                userId,
                SubscriptionType.BASIC,
                lastBillingDate
        );

        Invoice lastInvoice = invoice(
                UUID.randomUUID(),
                userId,
                subscription,
                lastBillingDate
        );

        when(subscriptionRepository.findAllActiveForBillingToday())
                .thenReturn(List.of(subscription));
        when(invoiceRepository.findSubscriptionIdsWithInvoiceForDate(
                any(),
                eq(nextBillingDate)
        )).thenReturn(Set.of());
        when(invoiceRepository.save(any(Invoice.class)))
                .thenAnswer(invocation -> {
                    Invoice invoice = invocation.getArgument(0);

                    if (invoice.getId() == null) {
                        invoice.setId(UUID.randomUUID());
                    }
                    return invoice;
                });

        service.createInvoices(nextBillingDate);
        ArgumentCaptor<Invoice> invoiceCaptor = ArgumentCaptor.forClass(Invoice.class);

        verify(invoiceRepository).save(invoiceCaptor.capture());
        Invoice invoice = invoiceCaptor.getValue();

        assertThat(invoice.getUserId()).isEqualTo(userId);
        assertThat(invoice.getSubscription()).isEqualTo(subscription);
        assertThat(invoice.getSubscriptionType()).isEqualTo(SubscriptionType.BASIC);
        assertThat(invoice.getBillingDate()).isEqualTo(nextBillingDate);
        assertThat(invoice.getCreatedAt()).isNotNull();
        assertThat(invoice.getAmount()).isEqualByComparingTo(SubscriptionType.BASIC.getPrice());
        verifyOutboxMessageCreated();
    }

    @Test
    void shouldNotCreateInvoiceWhenInvoiceAlreadyExistsForBillingDate() {
        LocalDate billingDate = LocalDate.of(2026, 5, 29);

        UUID subscriptionId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();

        Subscription subscription = subscription(
                subscriptionId,
                userId,
                SubscriptionType.PRO,
                LocalDate.of(2026, 4, 29)
        );

        Invoice existingInvoice = invoice(
                UUID.randomUUID(),
                userId,
                subscription,
                billingDate
        );

        when(subscriptionRepository.findAllActiveForBillingToday())
                .thenReturn(List.of(subscription));
        when(invoiceRepository.findSubscriptionIdsWithInvoiceForDate(
                any(),
                eq(billingDate)
        )).thenReturn(Set.of(subscriptionId));
        service.createInvoices(billingDate);
        verify(invoiceRepository, never()).save(any(Invoice.class));
        verify(outboxRepository, never()).save(any(OutboxMessage.class));
    }

    private void verifyOutboxMessageCreated() {
        ArgumentCaptor<OutboxMessage> outboxCaptor = ArgumentCaptor.forClass(OutboxMessage.class);
        verify(outboxRepository).save(outboxCaptor.capture());
        OutboxMessage message = outboxCaptor.getValue();

        assertThat(message.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(message.getPayload()).contains("\"invoiceId\"");
        assertThat(message.getCreatedAt()).isNotNull();
        assertThat(message.getRetryCount()).isZero();
    }

    private Subscription subscription(
            UUID id,
            UUID userId,
            SubscriptionType type,
            LocalDate activationDate
    ) {
        Subscription subscription = new Subscription();
        subscription.setId(id);
        subscription.setUserId(userId);
        subscription.setType(type);
        subscription.setActivationDate(activationDate);
        subscription.setActive(true);
        return subscription;
    }

    private Invoice invoice(
            UUID id,
            UUID userId,
            Subscription subscription,
            LocalDate billingDate
    ) {
        Invoice invoice = new Invoice();

        invoice.setId(id);
        invoice.setUserId(userId);
        invoice.setSubscription(subscription);
        invoice.setSubscriptionType(subscription.getType());
        invoice.setBillingDate(billingDate);
        invoice.setAmount(subscription.getType().getPrice());
        invoice.setCreatedAt(Instant.now());
        return invoice;
    }
}
