package com.example.service.subscription.dto;

import com.example.service.subscription.entity.SubscriptionType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.UUID;

public record ActivateSubscriptionRequest(
        @NotNull(message = "User ID is required") UUID userId,
        @NotNull(message = "Subscription type is required") SubscriptionType type,
        @NotNull(message = "Activation date is required") LocalDate activationDate
) {
}