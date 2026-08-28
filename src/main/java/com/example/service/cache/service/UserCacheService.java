package com.example.service.cache.service;

import com.example.service.cache.dto.ActiveCacheDto;
import com.example.service.cache.dto.InvoiceCacheDto;

import java.util.List;
import java.util.UUID;

public interface UserCacheService {
    ActiveCacheDto getActiveSubscription(UUID userId);
    List<InvoiceCacheDto> getInvoices(UUID userId, int page, int size);
}
