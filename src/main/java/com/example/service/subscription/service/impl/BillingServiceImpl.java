package com.example.service.subscription.service.impl;


import com.example.service.configuration.outbox.OutboxMessage;
import com.example.service.configuration.outbox.OutboxRepository;
import com.example.service.configuration.outbox.OutboxStatus;
import com.example.service.configuration.rabbit.RabbitConfig;
import com.example.service.subscription.dto.InvoiceCreatedEventDTO;
import com.example.service.subscription.entity.Invoice;
import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.repository.InvoiceRepository;
import com.example.service.subscription.repository.SubscriptionRepository;
import com.example.service.subscription.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BillingServiceImpl implements BillingService {

    private final InvoiceRepository invoiceRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final OutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    @SneakyThrows
    public void createInvoices(LocalDate now) {

        List<Subscription> subscriptionsForBilling = subscriptionRepository.findAllActiveForBillingToday();
        if (subscriptionsForBilling.isEmpty()) {
            return;
        }

        Set<UUID> subscriptionIds = subscriptionsForBilling.stream()
                .map(Subscription::getId)
                .collect(Collectors.toSet());

        Set<UUID> subscriptionsWithInvoices =
                invoiceRepository.findSubscriptionIdsWithInvoiceForDate(
                        subscriptionIds,
                        now
                );

        for (Subscription subscription : subscriptionsForBilling) {
            if (subscriptionsWithInvoices.contains(subscription.getId())) {
                continue;
            }

            Invoice invoice = new Invoice();
            invoice.setUserId(subscription.getUserId());
            invoice.setSubscription(subscription);
            invoice.setSubscriptionType(subscription.getType());
            invoice.setBillingDate(now);
            invoice.setAmount(subscription.getType().getPrice());
            invoice.setCreatedAt(Instant.now());

            Invoice savedInvoice = invoiceRepository.save(invoice);
            
            InvoiceCreatedEventDTO eventDto = new InvoiceCreatedEventDTO(
                    savedInvoice.getId(),
                    savedInvoice.getUserId(),
                    subscription.getId(),
                    savedInvoice.getSubscriptionType(),
                    savedInvoice.getAmount(),
                    savedInvoice.getBillingDate(),
                    savedInvoice.getCreatedAt()
            );

            OutboxMessage outboxMessage = OutboxMessage.builder()
                    .exchange(RabbitConfig.EXCHANGE)
                    .routingKey(RabbitConfig.INVOICE_CREATED_ROUTING_KEY)
                    .payload(objectMapper.writeValueAsString(eventDto))
                    .status(OutboxStatus.PENDING)
                    .createdAt(LocalDateTime.now())
                    .retryCount(0)
                    .build();

            outboxRepository.save(outboxMessage);
        }
    }
}
