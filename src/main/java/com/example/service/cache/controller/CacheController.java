package com.example.service.cache.controller;

import com.example.service.cache.dto.ActiveCacheDto;
import com.example.service.cache.dto.InvoiceCacheDto;
import com.example.service.cache.dto.UserCacheResponse;
import com.example.service.cache.service.UserCacheServiceImpl;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/cache/users")
public class CacheController {

    private final UserCacheServiceImpl userCacheServiceImpl;

    @GetMapping("/{userId}")
    public ResponseEntity<UserCacheResponse> getUserCache(
            @PathVariable UUID userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) int size
    ) {
        ActiveCacheDto activeSubscription = userCacheServiceImpl.getActiveSubscription(userId);
        List<InvoiceCacheDto> invoices = userCacheServiceImpl.getInvoices(userId, page, size);

        UserCacheResponse response = new UserCacheResponse(
                userId,
                activeSubscription,
                invoices,
                page,
                size
        );
        return ResponseEntity.ok(response);
    }
}

