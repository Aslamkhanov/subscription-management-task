package com.example.service.configuration.event;

import java.time.LocalDate;
import java.util.UUID;

public record SubscriptionActivatedEvent(
        UUID userId,
        String subscriptionType,
        LocalDate activationDate
) {
}
