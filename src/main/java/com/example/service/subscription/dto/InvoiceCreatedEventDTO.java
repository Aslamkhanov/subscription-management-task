package com.example.service.subscription.dto;

import com.example.service.subscription.entity.SubscriptionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceCreatedEventDTO(
        UUID invoiceId,
        UUID userId,
        UUID subscriptionId,
        SubscriptionType subscriptionType,
        BigDecimal amount,
        LocalDate billingDate,
        Instant createdAt
) {
}