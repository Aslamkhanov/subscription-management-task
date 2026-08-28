package com.example.service.subscription.dto;

import com.example.service.subscription.entity.SubscriptionType;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record DeactivateSubscriptionRequest(
        @NotNull(message = "User ID is required") UUID userId,
        @NotNull(message = "Subscription type is required") SubscriptionType type
) {
}
