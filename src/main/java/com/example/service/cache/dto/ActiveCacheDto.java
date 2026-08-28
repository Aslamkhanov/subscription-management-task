package com.example.service.cache.dto;

import java.time.LocalDate;

public record ActiveCacheDto(
        String subscriptionType,
        LocalDate activationDate
) {
}
