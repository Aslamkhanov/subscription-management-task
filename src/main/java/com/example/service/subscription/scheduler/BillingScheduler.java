package com.example.service.subscription.scheduler;

import com.example.service.subscription.service.BillingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

@Slf4j
@Component
@RequiredArgsConstructor
public class BillingScheduler {

    private final BillingService billingService;

    @Scheduled(cron = "0 5 0 * * ?")
    public void runDailyBilling() {
        LocalDate today = LocalDate.now();
        log.info("Starting daily billing job for date: {}", today);

        try {
            billingService.createInvoices(today);
            log.info("Daily billing job successfully finished for date: {}", today);
        } catch (Exception e) {
            log.error("Error occurred during daily billing job: {}", e.getMessage(), e);
        }
    }
}
