package com.example.service.cache.service;


import com.example.service.cache.dto.ActiveCacheDto;
import com.example.service.cache.dto.InvoiceCacheDto;
import com.example.service.subscription.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
@Slf4j
public class UserCacheServiceImpl implements UserCacheService {

    private static final String ACTIVE_SUBSCRIPTION_KEY = "user:active-subscription:%s";
    private static final String USER_INVOICES_KEY = "user:invoices:%s";
    private static final String INVOICE_KEY = "invoice:%s";

    private final RedisTemplate<String, String> redisTemplate;
    private final InvoiceRepository invoiceRepository;
    private final ObjectMapper objectMapper;

    @Override
    public ActiveCacheDto getActiveSubscription(UUID userId) {
        try {
            String key = ACTIVE_SUBSCRIPTION_KEY.formatted(userId);
            String json = redisTemplate.opsForValue().get(key);

            if (json == null || json.isBlank()) {
                return null;
            }

            return objectMapper.readValue(json, ActiveCacheDto.class);
        } catch (RedisConnectionFailureException e) {
            log.error("Redis недоступен при получении подписки для пользователя {}", userId, e);
            return getActiveSubscriptionFallback(userId);
        } catch (JacksonException e) {
            throw new RuntimeException("Ошибка десериализации активной подписки из Redis", e);
        }
    }

    @Override
    public List<InvoiceCacheDto> getInvoices(UUID userId, int page, int size) {
        try {
            String userInvoicesKey = USER_INVOICES_KEY.formatted(userId);

            long start = (long) page * size;
            long end = start + size - 1;

            Set<String> invoiceIds = redisTemplate.opsForZSet()
                    .reverseRange(userInvoicesKey, start, end);

            if (invoiceIds == null || invoiceIds.isEmpty()) {
                return List.of();
            }

            List<String> invoiceKeys = invoiceIds.stream()
                    .map(INVOICE_KEY::formatted)
                    .collect(Collectors.toList());

            List<String> invoiceJsonList = redisTemplate.opsForValue().multiGet(invoiceKeys);

            if (invoiceJsonList == null || invoiceJsonList.isEmpty()) {
                return List.of();
            }

            List<InvoiceCacheDto> invoices = new ArrayList<>();
            for (String json : invoiceJsonList) {
                if (json == null || json.isBlank()) {
                    continue;
                }
                invoices.add(objectMapper.readValue(json, InvoiceCacheDto.class));
            }

            return invoices;
        } catch (RedisConnectionFailureException e) {
            log.error("Redis недоступен при получении счетов для пользователя {}", userId, e);
            return getInvoicesFallback(userId, page, size);
        } catch (JacksonException e) {
            throw new RuntimeException("Ошибка десериализации счётов из Redis", e);
        }
    }

    private ActiveCacheDto getActiveSubscriptionFallback(UUID userId) {
        log.error("Redis недоступен при получении подписки для пользователя {}", userId);

        throw new RedisConnectionFailureException(
                String.format("Сервис кэширования временно недоступен для пользователя %s. " +
                        "Пожалуйста, повторите запрос позже.", userId)
        );
    }

    private List<InvoiceCacheDto> getInvoicesFallback(UUID userId, int page, int size) {
        log.warn("Redis недоступен. Переключаемся на PostgreSQL для пользователя {}", userId);
        try {
            Pageable pageable = PageRequest.of(
                    page,
                    size,
                    Sort.by(Sort.Direction.DESC, "createdAt")
            );

            return invoiceRepository.findByUserId(userId, pageable)
                    .stream()
                    .map(invoice -> new InvoiceCacheDto(
                            invoice.getId(),
                            invoice.getBillingDate(),
                            invoice.getAmount(),
                            invoice.getSubscriptionType().name(),
                            invoice.getSubscription().getActivationDate()
                    ))
                    .toList();
        } catch (DataAccessException e) {
            log.error("PostgreSQL тоже недоступен для пользователя {}", userId, e);
            throw new RuntimeException("Не удалось получить счета: Redis и PostgreSQL недоступны", e);
        }
    }
}