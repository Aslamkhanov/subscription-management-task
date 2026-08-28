package com.example.service.subscription.service;

import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.entity.SubscriptionType;

import java.time.LocalDate;
import java.util.UUID;

public interface SubscriptionService {
    Subscription activate(UUID userId, SubscriptionType type, LocalDate activationDate);

    void deactivate(UUID userId, SubscriptionType type);
}
