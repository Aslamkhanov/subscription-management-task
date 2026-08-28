package com.example.service.configuration.outbox;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxScheduler {

    private static final int MAX_RETRIES = 5;
    private static final int BATCH_SIZE = 50;

    private final OutboxRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelay = 5000)
    public void processOutboxMessages() {

        log.debug("Starting outbox messages processing job...");

        List<OutboxMessage> pendingMessages =
                outboxRepository.findTopPendingForProcessing(
                        OutboxStatus.PENDING,
                        MAX_RETRIES,
                        PageRequest.of(0, BATCH_SIZE)
                );
        if (pendingMessages.isEmpty()) {
            return;
        }
        log.info("Found {} pending outbox messages to process", pendingMessages.size());

        for (OutboxMessage message : pendingMessages) {
            try {
                rabbitTemplate.convertAndSend(
                        message.getExchange(),
                        message.getRoutingKey(),
                        message.getPayload()
                );
                handleSuccess(message.getId());
            } catch (Exception exception) {
                handleFailure(
                        message.getId(),
                        exception
                );
            }
        }
    }

    private void handleSuccess(UUID messageId) {

        transactionTemplate.executeWithoutResult(status ->
                outboxRepository.findById(messageId).ifPresent(message -> {

                    message.setStatus(OutboxStatus.SENT);
                    message.setProcessedAt(LocalDateTime.now());
                    message.setErrorMessage(null);

                    outboxRepository.save(message);
                    log.debug("Successfully sent outbox message with ID: {}", messageId);
                })
        );
    }

    private void handleFailure(
            UUID messageId,
            Throwable exception
    ) {

        transactionTemplate.executeWithoutResult(status ->
                outboxRepository.findById(messageId).ifPresent(message -> {

                    log.error("Failed to send outbox message with ID: {}. Error: {}",
                            messageId, exception.getMessage(), exception);
                    int currentRetries = message.getRetryCount() + 1;

                    message.setRetryCount(currentRetries);
                    message.setErrorMessage(exception.getMessage());

                    if (currentRetries >= MAX_RETRIES) {
                        message.setStatus(OutboxStatus.FAILED);
                        log.error("Outbox message with ID: {} reached max retries. Marked as FAILED", messageId);
                    } else {
                        message.setStatus(OutboxStatus.PENDING);
                    }
                    outboxRepository.save(message);
                })
        );
    }
}