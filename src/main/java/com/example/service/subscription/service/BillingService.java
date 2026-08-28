package com.example.service.subscription.service;

import java.time.LocalDate;

public interface BillingService {
    void createInvoices(LocalDate now);
}
