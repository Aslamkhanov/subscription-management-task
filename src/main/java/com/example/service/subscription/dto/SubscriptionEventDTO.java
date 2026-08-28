package com.example.service.subscription.dto;

import com.example.service.subscription.entity.SubscriptionType;

import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionEventDTO(
        UUID subscriptionId,
        UUID userId,
        SubscriptionType type,
        String eventType,
        LocalDate activationDate,
        LocalDate deactivationDate
) {
}