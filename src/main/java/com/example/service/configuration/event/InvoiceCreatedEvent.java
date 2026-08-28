package com.example.service.configuration.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceCreatedEvent(
        UUID invoiceId,
        UUID userId,
        LocalDate billingDate,
        BigDecimal amount,
        String subscriptionType,
        LocalDate activationDate,
        Instant createdAt
) {
}
