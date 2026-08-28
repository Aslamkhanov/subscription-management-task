package com.example.service.subscription.repository;

import com.example.service.subscription.entity.Subscription;
import com.example.service.subscription.entity.SubscriptionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    Optional<Subscription> findByUserIdAndIsActiveTrue(UUID userId);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Subscription s
            set s.isActive = false,
                s.deactivationDate = current_date
            where s.userId = :userId
              and s.isActive = true
              and s.type = :type
            """)
    int deactivateByUserIdAndType(@Param("userId") UUID userId, @Param("type") SubscriptionType type);

    @Query("""
            select s from Subscription s
            where s.isActive = true
              and extract(day from s.activationDate) = extract(day from current_date)
            """)
    List<Subscription> findAllActiveForBillingToday();
}
