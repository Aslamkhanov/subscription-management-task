package com.example.service.cache.dto;

import java.util.List;
import java.util.UUID;

public record UserCacheResponse(
        UUID userId,
        ActiveCacheDto activeSubscription,
        List<InvoiceCacheDto> invoices,
        int page,
        int size
) {
}
