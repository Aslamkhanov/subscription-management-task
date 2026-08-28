package com.example.service.subscription.repository;

import com.example.service.subscription.entity.Invoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, UUID> {

    Page<Invoice> findByUserId(UUID userId, Pageable pageable);

    @Query("""
                select i.subscription.id
                from Invoice i
                where i.subscription.id in :subscriptionIds
                  and i.billingDate = :billingDate
            """)
    Set<UUID> findSubscriptionIdsWithInvoiceForDate(
            @Param("subscriptionIds") Collection<UUID> subscriptionIds,
            @Param("billingDate") LocalDate billingDate
    );
}
