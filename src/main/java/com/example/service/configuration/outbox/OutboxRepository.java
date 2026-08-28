package com.example.service.configuration.outbox;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select o from OutboxMessage o
            where o.status = :status
              and o.retryCount < :maxRetries
            order by o.createdAt asc
            """)
    List<OutboxMessage> findTopPendingForProcessing(
            @Param("status") OutboxStatus status,
            @Param("maxRetries") int maxRetries,
            Pageable pageable
    );
}
