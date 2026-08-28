package com.example.service.subscription.entity;

import lombok.Getter;

import java.math.BigDecimal;

@Getter
public enum SubscriptionType {
    BASIC(BigDecimal.valueOf(100)),
    PRO(BigDecimal.valueOf(200));

    private final BigDecimal price;

    SubscriptionType(BigDecimal price) {
        this.price = price;
    }
}
