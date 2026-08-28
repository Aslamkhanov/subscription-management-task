package com.example.service.configuration.event;

import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionDeactivatedEvent(
        UUID userId,
        String subscriptionType,
        LocalDate deactivationDate
) {
}
