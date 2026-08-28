package com.example.service.cache.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record InvoiceCacheDto(
        UUID invoiceId,
        LocalDate billingDate,
        BigDecimal amount,
        String subscriptionType,
        LocalDate activationDate
) {
}
